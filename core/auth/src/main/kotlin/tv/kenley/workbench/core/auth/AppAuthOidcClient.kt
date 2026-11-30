package tv.kenley.workbench.core.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.EndSessionRequest
import net.openid.appauth.GrantTypeValues
import net.openid.appauth.ResponseTypeValues
import net.openid.appauth.TokenRequest
import net.openid.appauth.TokenResponse

private const val TIMEOUT_MILLIS = 15_000

/**
 * [OidcClient] on AppAuth: authorization code with PKCE in a Custom Tab, plus Cognito's `resource`
 * parameter, its `/logout` parameters and token revocation, which AppAuth doesn't do (LLD 2,
 * section 3). It needs a browser and the network, so Kover leaves it out; the logic that decides
 * what to do with its results lives in [AuthManager], which is tested with a fake.
 */
internal class AppAuthOidcClient(
  context: Context,
  private val config: IdentityConfig,
  private val ioDispatcher: CoroutineDispatcher,
) : OidcClient {
  private val service by lazy { AuthorizationService(context.applicationContext) }
  private val discoveryMutex = Mutex()
  private var discovered: AuthorizationServiceConfiguration? = null

  override suspend fun authorizationIntent(): Intent {
    val request =
      AuthorizationRequest.Builder(
          configuration(),
          config.clientId,
          ResponseTypeValues.CODE,
          Uri.parse(config.redirectUri),
        )
        .setScopes(config.scopes)
        .setAdditionalParameters(mapOf("resource" to config.resource))
        .build()
    return service.getAuthorizationRequestIntent(request)
  }

  override suspend fun completeAuthorization(result: Intent?): TokenSet {
    val response = result?.let(AuthorizationResponse::fromIntent)
    if (response == null) {
      val error = result?.let(AuthorizationException::fromIntent)
      if (error == null || error == AuthorizationException.GeneralErrors.USER_CANCELED_AUTH_FLOW) {
        throw SignInCancelledException()
      }
      throw IOException("Authorization failed: ${error.error}", error)
    }
    return tokens(response.createTokenExchangeRequest(mapOf("resource" to config.resource)))
  }

  override suspend fun refresh(refreshToken: String): TokenSet =
    tokens(
      TokenRequest.Builder(configuration(), config.clientId)
        .setGrantType(GrantTypeValues.REFRESH_TOKEN)
        .setRefreshToken(refreshToken)
        .setAdditionalParameters(mapOf("resource" to config.resource))
        .build(),
    )

  override suspend fun revoke(refreshToken: String) {
    val endpoint = configuration().discoveryDoc?.docJson?.optString("revocation_endpoint").orEmpty()
    if (endpoint.isEmpty()) return
    val body = form("token" to refreshToken, "client_id" to config.clientId)
    withContext(ioDispatcher) {
      val connection = URL(endpoint).openConnection() as HttpURLConnection
      try {
        connection.requestMethod = "POST"
        connection.connectTimeout = TIMEOUT_MILLIS
        connection.readTimeout = TIMEOUT_MILLIS
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        connection.outputStream.use { it.write(body.encodeToByteArray()) }
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
          throw IOException("Revocation failed with HTTP ${connection.responseCode}")
        }
      } finally {
        connection.disconnect()
      }
    }
  }

  override suspend fun endSessionIntent(idToken: String?): Intent? {
    val configuration = configuration()
    if (configuration.endSessionEndpoint == null) return null
    val request =
      EndSessionRequest.Builder(configuration)
        .setIdTokenHint(idToken)
        .setPostLogoutRedirectUri(Uri.parse(config.postLogoutRedirectUri))
        // Cognito's /logout reads these instead of the OpenID Connect names.
        .setAdditionalParameters(
          mapOf("client_id" to config.clientId, "logout_uri" to config.postLogoutRedirectUri),
        )
        .build()
    return service.getEndSessionRequestIntent(request)
  }

  private suspend fun configuration(): AuthorizationServiceConfiguration = discoveryMutex.withLock {
    discovered ?: discover().also { discovered = it }
  }

  private suspend fun discover(): AuthorizationServiceConfiguration =
    suspendCancellableCoroutine { continuation ->
      AuthorizationServiceConfiguration.fetchFromIssuer(Uri.parse(config.issuer)) { found, error ->
        continuation.resumeWith(
          runCatching {
            found ?: throw IOException("Couldn't read the identity provider's configuration", error)
          },
        )
      }
    }

  private suspend fun tokens(request: TokenRequest): TokenSet =
    suspendCancellableCoroutine { continuation ->
      service.performTokenRequest(request) { response, error ->
        continuation.resumeWith(runCatching { tokenSet(response, error) })
      }
    }
}

private fun tokenSet(response: TokenResponse?, error: AuthorizationException?): TokenSet {
  if (response == null) {
    // invalid_grant and friends: the code or refresh token is no good any more.
    if (error?.type == AuthorizationException.TYPE_OAUTH_TOKEN_ERROR) {
      throw RefreshRejectedException(error)
    }
    throw IOException("Token request failed", error)
  }
  return response.toTokenSet()
}

private fun TokenResponse.toTokenSet(): TokenSet {
  val token = accessToken ?: throw IOException("No access token")
  val expiresAt = accessTokenExpirationTime ?: throw IOException("No access token expiry")
  return TokenSet(token, Instant.ofEpochMilli(expiresAt), refreshToken, idToken)
}

private fun form(vararg fields: Pair<String, String>): String =
  fields.joinToString("&") { (name, value) ->
    "${URLEncoder.encode(name, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
  }
