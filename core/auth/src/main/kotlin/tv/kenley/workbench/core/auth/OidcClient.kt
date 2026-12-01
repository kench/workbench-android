package tv.kenley.workbench.core.auth

import android.content.Intent
import java.io.IOException
import java.time.Instant

/** The OpenID Connect calls Workbench makes. [AppAuthOidcClient] makes them with AppAuth. */
interface OidcClient {
  /** The intent that opens the authorization request in a browser tab. */
  suspend fun authorizationIntent(): Intent

  /**
   * Exchanges the browser tab's [result] for tokens.
   *
   * @throws SignInCancelledException when the person closed the tab.
   * @throws IOException when sign-in failed.
   */
  suspend fun completeAuthorization(result: Intent?): TokenSet

  /**
   * Gets new tokens with [refreshToken].
   *
   * @throws RefreshRejectedException when the identity provider rejects the refresh token.
   * @throws IOException on network or server errors, which are worth retrying later.
   */
  suspend fun refresh(refreshToken: String): TokenSet

  /** Revokes [refreshToken] and the access tokens issued with it. */
  suspend fun revoke(refreshToken: String)

  /** The intent that ends the browser session, or null if the provider has no logout endpoint. */
  suspend fun endSessionIntent(idToken: String?): Intent?
}

/** A token response. The identity provider may leave out the refresh and ID tokens on refresh. */
data class TokenSet(
  val accessToken: String,
  val accessTokenExpiresAt: Instant,
  val refreshToken: String?,
  val idToken: String?,
)

class SignInCancelledException : Exception("Sign-in was cancelled")

class RefreshRejectedException(cause: Throwable? = null) :
  Exception("The identity provider rejected the refresh token", cause)
