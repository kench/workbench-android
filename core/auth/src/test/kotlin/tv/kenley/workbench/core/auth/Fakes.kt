package tv.kenley.workbench.core.auth

import android.content.Intent
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Base64

/** An unsigned JWT with [claims] as its payload, which is all [accountFromIdToken] reads. */
fun idToken(claims: String): String {
  val encoder = Base64.getUrlEncoder().withoutPadding()
  val header = encoder.encodeToString("""{"alg":"none"}""".encodeToByteArray())
  return "$header.${encoder.encodeToString(claims.encodeToByteArray())}.signature"
}

class TestClock(var now: Instant = Instant.parse("2026-11-30T12:00:00Z")) : Clock() {
  override fun instant(): Instant = now

  override fun getZone(): ZoneId = ZoneOffset.UTC

  override fun withZone(zone: ZoneId?): Clock = this

  fun advance(duration: Duration) {
    now = now.plus(duration)
  }
}

class FakeOidcClient(private val clock: Clock) : OidcClient {
  val authorizationIntent = Intent("sign-in")
  val endSessionIntent = Intent("sign-out")
  var discoveryFails = false
  var authorizationResult: () -> TokenSet = { tokens(refreshToken = "refresh-1") }
  var refreshResult: () -> TokenSet = { tokens(access = "access-2") }
  var revokeFails = false
  var endSessionResult: () -> Intent? = { endSessionIntent }

  val refreshedWith = mutableListOf<String>()
  val revoked = mutableListOf<String>()
  val endedSessionsFor = mutableListOf<String?>()

  override suspend fun authorizationIntent(): Intent {
    if (discoveryFails) throw IOException("offline")
    return authorizationIntent
  }

  override suspend fun completeAuthorization(result: Intent?): TokenSet = authorizationResult()

  override suspend fun refresh(refreshToken: String): TokenSet {
    refreshedWith += refreshToken
    return refreshResult()
  }

  override suspend fun revoke(refreshToken: String) {
    revoked += refreshToken
    if (revokeFails) throw IOException("offline")
  }

  override suspend fun endSessionIntent(idToken: String?): Intent? {
    endedSessionsFor += idToken
    return endSessionResult()
  }

  fun tokens(
    access: String = "access-1",
    lifetime: Duration = Duration.ofHours(1),
    refreshToken: String? = null,
    idToken: String? = idToken("""{"sub":"person-1","name":"Kenley"}"""),
  ) = TokenSet(access, clock.instant().plus(lifetime), refreshToken, idToken)
}

class InMemoryTokenStore(var saved: StoredAuth? = null) : TokenStore {
  var loadError: Exception? = null
  var clearFails = false
  var saves = 0

  override suspend fun load(): StoredAuth? {
    loadError?.let { throw it }
    return saved
  }

  override suspend fun save(auth: StoredAuth) {
    saves++
    saved = auth
  }

  override suspend fun clear() {
    saved = null
    if (clearFails) throw IOException("read-only")
  }
}
