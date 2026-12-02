package tv.kenley.workbench.core.auth

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.security.GeneralSecurityException
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.auth.AuthState.SignedOut.Reason

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AuthManagerTest {
  private val config = IdentityConfig.Workbench.copy(clientId = "client")
  private val clock = TestClock()
  private val client = FakeOidcClient(clock)
  private val saved = StoredAuth("refresh-1", "id-1", "person-1", "Kenley")
  private val signedIn = AuthState.SignedIn(Account("person-1", "Kenley"))
  private var signOuts = 0
  private val logged = mutableListOf<String>()

  private fun TestScope.manager(
    store: TokenStore = InMemoryTokenStore(),
    identity: IdentityConfig = config,
  ): AuthManager =
    AuthManager(
        identity,
        client,
        store,
        clock,
        backgroundScope,
        setOf(SignOutListener { signOuts++ }),
        { _, message -> logged += message },
      )
      .also { runCurrent() }

  @Test
  fun startsSignedOut_withNoSavedSession() = runTest {
    val manager = manager()

    assertEquals(AuthState.SignedOut(), manager.state.value)
    assertNull(manager.accessToken())
  }

  @Test
  fun startsSignedIn_withASavedSession() = runTest {
    assertEquals(signedIn, manager(InMemoryTokenStore(saved)).state.value)
  }

  @Test
  fun startsNotConfigured_withoutAClientId() = runTest {
    val manager = manager(identity = IdentityConfig.Workbench.copy(clientId = ""))

    assertEquals(AuthState.NotConfigured, manager.state.value)
    assertNull(manager.signInIntent())
  }

  @Test
  fun unreadableSession_isClearedAndExpires() = runTest {
    for (error in
      listOf(IOException(), GeneralSecurityException(), SerializationException("bad json"))) {
      val store = InMemoryTokenStore(saved).apply { loadError = error }

      val manager = manager(store)

      assertEquals(AuthState.SignedOut(Reason.SessionExpired), manager.state.value)
      assertNull(store.saved)
    }
  }

  @Test
  fun unreadableSession_thatCannotBeCleared_stillExpires() = runTest {
    val store =
      InMemoryTokenStore(saved).apply {
        loadError = IOException()
        clearFails = true
      }

    assertEquals(AuthState.SignedOut(Reason.SessionExpired), manager(store).state.value)
  }

  @Test
  fun signIn_savesTheSession() = runTest {
    val store = InMemoryTokenStore()
    val manager = manager(store)

    assertSame(client.authorizationIntent, manager.signInIntent())
    manager.completeSignIn(Intent())

    assertEquals(signedIn, manager.state.value)
    assertEquals(
      StoredAuth("refresh-1", client.tokens().idToken, "person-1", "Kenley"),
      store.saved,
    )
    assertEquals("access-1", manager.accessToken())
    assertEquals(emptyList<String>(), client.refreshedWith)
  }

  @Test
  fun signInIntent_offline_fails() = runTest {
    client.discoveryFails = true
    val manager = manager()

    assertNull(manager.signInIntent())
    assertEquals(AuthState.SignedOut(Reason.SignInFailed), manager.state.value)
    assertEquals(listOf("Sign-in couldn't start: IOException"), logged)
  }

  @Test
  fun signIn_cancelled_staysSignedOut() = runTest {
    client.authorizationResult = { throw SignInCancelledException() }
    val manager = manager()

    manager.completeSignIn(null)

    assertEquals(AuthState.SignedOut(), manager.state.value)
    assertEquals(emptyList<String>(), logged)
  }

  @Test
  fun signIn_cancelledWhileSignedIn_staysSignedIn() = runTest {
    client.authorizationResult = { throw SignInCancelledException() }
    val manager = manager(InMemoryTokenStore(saved))

    manager.completeSignIn(null)
    client.authorizationResult = { throw IOException() }
    manager.completeSignIn(null)

    assertEquals(signedIn, manager.state.value)
  }

  @Test
  fun signIn_failures_reportSignInFailed() = runTest {
    val failures: List<() -> TokenSet> =
      listOf(
        { throw IOException() },
        { throw RefreshRejectedException() },
        { throw GeneralSecurityException() },
        { client.tokens(refreshToken = null) },
        { client.tokens(refreshToken = "refresh-1", idToken = null) },
        { client.tokens(refreshToken = "refresh-1", idToken = "not-a-jwt") },
      )
    for (failure in failures) {
      client.authorizationResult = failure
      val manager = manager()

      manager.completeSignIn(Intent())

      assertEquals(AuthState.SignedOut(Reason.SignInFailed), manager.state.value)
    }
    assertEquals(
      listOf(
        "IOException",
        "RefreshRejectedException",
        "GeneralSecurityException",
        "IOException",
        "IOException",
        "IllegalArgumentException",
      ),
      logged.map { it.removePrefix("Sign-in didn't finish: ") },
    )
    // Only class names: no tokens.
    assertTrue(logged.none { "refresh-1" in it || "access-" in it || "jwt" in it })
  }

  @Test
  fun accessToken_refreshesWhenAboutToExpire() = runTest {
    val manager = manager(InMemoryTokenStore(saved))

    assertEquals("access-2", manager.accessToken())
    assertEquals(listOf("refresh-1"), client.refreshedWith)
    assertEquals("access-2", manager.accessToken())

    clock.advance(Duration.ofMinutes(59).plusSeconds(1))
    client.refreshResult = { client.tokens(access = "access-3") }
    assertEquals("access-3", manager.accessToken())
    assertEquals(listOf("refresh-1", "refresh-1"), client.refreshedWith)
  }

  @Test
  fun refresh_savesARotatedRefreshTokenAndNewName() = runTest {
    val store = InMemoryTokenStore(saved)
    val newIdToken = idToken("""{"sub":"person-1","name":"Kenley C"}""")
    client.refreshResult = { client.tokens(refreshToken = "refresh-2", idToken = newIdToken) }
    val manager = manager(store)

    assertEquals("access-1", manager.accessToken())

    assertEquals(StoredAuth("refresh-2", newIdToken, "person-1", "Kenley C"), store.saved)
    assertEquals(AuthState.SignedIn(Account("person-1", "Kenley C")), manager.state.value)
  }

  @Test
  fun refresh_withoutNewTokens_keepsTheSession() = runTest {
    val store = InMemoryTokenStore(saved)
    client.refreshResult = { client.tokens(idToken = null) }
    val manager = manager(store)

    assertEquals("access-1", manager.accessToken())

    assertEquals(saved, store.saved)
    assertEquals(0, store.saves)
  }

  @Test
  fun refresh_rejected_expiresTheSession() = runTest {
    val store = InMemoryTokenStore(saved)
    client.refreshResult = { throw RefreshRejectedException() }
    val manager = manager(store)

    assertNull(manager.accessToken())

    assertEquals(AuthState.SignedOut(Reason.SessionExpired), manager.state.value)
    assertNull(store.saved)
  }

  @Test
  fun refresh_offline_keepsTheSession() = runTest {
    val store = InMemoryTokenStore(saved)
    client.refreshResult = { throw IOException() }
    val manager = manager(store)

    assertNull(manager.accessToken())

    assertEquals(signedIn, manager.state.value)
    assertEquals(saved, store.saved)
  }

  @Test
  fun concurrentCalls_shareOneRefresh() = runTest {
    val manager = manager(InMemoryTokenStore(saved))

    val first = async { manager.accessToken() }
    val second = async { manager.accessToken() }

    assertEquals("access-2", first.await())
    assertEquals("access-2", second.await())
    assertEquals(listOf("refresh-1"), client.refreshedWith)
  }

  @Test
  fun refreshAfterRejection_refreshesOnlyTheRejectedToken() = runTest {
    val manager = manager(InMemoryTokenStore(saved))
    assertEquals("access-2", manager.accessToken())

    assertEquals("access-2", manager.refreshAfterRejection("access-1"))
    assertEquals(listOf("refresh-1"), client.refreshedWith)

    client.refreshResult = { client.tokens(access = "access-3") }
    assertEquals("access-3", manager.refreshAfterRejection("access-2"))
    assertEquals(listOf("refresh-1", "refresh-1"), client.refreshedWith)
  }

  @Test
  fun refreshAfterRejection_signedOut_returnsNull() = runTest {
    assertNull(manager().refreshAfterRejection("access-1"))
  }

  @Test
  fun signOut_revokesAndEndsTheBrowserSession() = runTest {
    val store = InMemoryTokenStore(saved)
    val manager = manager(store)

    assertSame(client.endSessionIntent, manager.signOut())

    assertEquals(AuthState.SignedOut(), manager.state.value)
    assertNull(store.saved)
    assertEquals(listOf("refresh-1"), client.revoked)
    assertEquals(listOf<String?>("id-1"), client.endedSessionsFor)
    assertNull(manager.accessToken())
    assertEquals(1, signOuts)
  }

  @Test
  fun signOut_offline_stillSignsOut() = runTest {
    client.revokeFails = true
    client.endSessionResult = { throw IOException() }
    val manager = manager(InMemoryTokenStore(saved))

    assertNull(manager.signOut())

    assertEquals(AuthState.SignedOut(), manager.state.value)
    assertEquals(1, signOuts)
  }

  @Test
  fun signOut_signedOut_doesNothing() = runTest {
    val manager = manager()

    assertNull(manager.signOut())

    assertEquals(emptyList<String>(), client.revoked)
    assertEquals(0, signOuts)
  }

  @Test
  fun expiredSession_isNotASignOut() = runTest {
    client.refreshResult = { throw RefreshRejectedException(IOException()) }
    val manager = manager(InMemoryTokenStore(saved))

    assertNull(manager.accessToken())

    assertEquals(AuthState.SignedOut(Reason.SessionExpired), manager.state.value)
    assertEquals(0, signOuts)
  }
}
