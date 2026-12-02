package tv.kenley.workbench.core.auth

import android.content.Intent
import java.io.IOException
import java.security.GeneralSecurityException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException

private const val TAG = "WorkbenchAuth"

/** Refresh this long before the access token expires, so it doesn't expire in flight. */
private val EXPIRY_MARGIN: Duration = Duration.ofMinutes(1)

/**
 * Owns the session (LLD 2, sections 3 to 5). One [Mutex] guards it, so concurrent API calls share
 * one refresh, and a rotated refresh token is saved before the new access token is handed out.
 */
@Singleton
class AuthManager
// Each parameter is a collaborator Hilt injects; grouping them would only hide what it uses.
@Suppress("LongParameterList")
@Inject
constructor(
  private val config: IdentityConfig,
  private val client: OidcClient,
  private val store: TokenStore,
  private val clock: Clock,
  @AuthScope scope: CoroutineScope,
  private val signOutListeners: Set<@JvmSuppressWildcards SignOutListener>,
  private val log: DiagnosticLog,
) : AuthRepository, AccessTokenProvider {
  private val mutableState = MutableStateFlow<AuthState>(AuthState.Loading)
  override val state: StateFlow<AuthState> = mutableState.asStateFlow()

  private val mutex = Mutex()
  private var loaded = false
  private var session: StoredAuth? = null
  private var access: AccessToken? = null

  init {
    scope.launch { mutex.withLock { ensureLoaded() } }
  }

  override suspend fun signInIntent(): Intent? {
    if (!config.isConfigured) return null
    return try {
      client.authorizationIntent()
    } catch (e: IOException) {
      log.warn(TAG, "Sign-in couldn't start: ${describeFailure(e)}")
      mutableState.value = AuthState.SignedOut(AuthState.SignedOut.Reason.SignInFailed)
      null
    }
  }

  override suspend fun completeSignIn(result: Intent?) {
    mutex.withLock {
      ensureLoaded()
      try {
        val tokens = client.completeAuthorization(result)
        val refreshToken = tokens.refreshToken ?: throw IOException("No refresh token")
        val account = accountFromIdToken(tokens.idToken ?: throw IOException("No ID token"))
        val newSession =
          StoredAuth(refreshToken, tokens.idToken, account.subject, account.displayName)
        store.save(newSession)
        session = newSession
        access = AccessToken(tokens.accessToken, tokens.accessTokenExpiresAt)
        mutableState.value = AuthState.SignedIn(account)
      } catch (expected: SignInCancelledException) {
        if (session == null) mutableState.value = AuthState.SignedOut()
      } catch (e: RefreshRejectedException) {
        signInFailed(e)
      } catch (e: IOException) {
        signInFailed(e)
      } catch (e: GeneralSecurityException) {
        signInFailed(e)
      } catch (e: IllegalArgumentException) {
        signInFailed(e)
      }
    }
  }

  override suspend fun signOut(): Intent? {
    val ended =
      mutex.withLock {
        ensureLoaded()
        session.also { forget(AuthState.SignedOut()) }
      } ?: return null
    signOutListeners.forEach { it.onSignedOut() }
    // Best effort: the session is gone here either way.
    try {
      client.revoke(ended.refreshToken)
    } catch (ignored: IOException) {
      // The refresh token expires on its own.
    }
    return try {
      client.endSessionIntent(ended.idToken)
    } catch (ignored: IOException) {
      null
    }
  }

  override suspend fun accessToken(): String? = mutex.withLock {
    ensureLoaded()
    val current = access
    if (current != null && current.expiresAt.isAfter(clock.instant().plus(EXPIRY_MARGIN))) {
      current.value
    } else {
      refreshLocked()
    }
  }

  override suspend fun refreshAfterRejection(rejected: String): String? = mutex.withLock {
    ensureLoaded()
    val current = access
    if (current != null && current.value != rejected) current.value else refreshLocked()
  }

  /** Call with [mutex] held. */
  private suspend fun refreshLocked(): String? {
    val current = session ?: return null
    return try {
      val tokens = client.refresh(current.refreshToken)
      val account = tokens.idToken?.let(::accountFromIdToken)
      val updated =
        current.copy(
          refreshToken = tokens.refreshToken ?: current.refreshToken,
          idToken = tokens.idToken ?: current.idToken,
          displayName = account?.displayName ?: current.displayName,
        )
      if (updated != current) {
        store.save(updated)
        session = updated
        mutableState.value = AuthState.SignedIn(Account(updated.subject, updated.displayName))
      }
      access = AccessToken(tokens.accessToken, tokens.accessTokenExpiresAt)
      tokens.accessToken
    } catch (expected: RefreshRejectedException) {
      forget(AuthState.SignedOut(AuthState.SignedOut.Reason.SessionExpired))
      null
    } catch (ignored: IOException) {
      // Offline or a server error: keep the session and try again on the next call.
      null
    }
  }

  /** Call with [mutex] held. */
  private suspend fun ensureLoaded() {
    if (loaded) return
    loaded = true
    if (!config.isConfigured) {
      mutableState.value = AuthState.NotConfigured
      return
    }
    session =
      try {
        store.load()
      } catch (ignored: IOException) {
        unreadable()
      } catch (ignored: GeneralSecurityException) {
        unreadable()
      } catch (ignored: SerializationException) {
        unreadable()
      }
    val saved = session
    if (saved != null) {
      mutableState.value = AuthState.SignedIn(Account(saved.subject, saved.displayName))
    } else if (mutableState.value == AuthState.Loading) {
      mutableState.value = AuthState.SignedOut()
    }
  }

  /** The saved session can't be read, for example after a backup restore. Start over. */
  private suspend fun unreadable(): StoredAuth? {
    forget(AuthState.SignedOut(AuthState.SignedOut.Reason.SessionExpired))
    return null
  }

  /** Call with [mutex] held. */
  private suspend fun forget(newState: AuthState) {
    session = null
    access = null
    try {
      store.clear()
    } catch (ignored: IOException) {
      // The session is forgotten in memory, and the next save overwrites the file.
    }
    mutableState.value = newState
  }

  private fun signInFailed(error: Exception) {
    log.warn(TAG, "Sign-in didn't finish: ${describeFailure(error)}")
    if (session == null) {
      mutableState.value = AuthState.SignedOut(AuthState.SignedOut.Reason.SignInFailed)
    }
  }
}

private data class AccessToken(val value: String, val expiresAt: Instant)
