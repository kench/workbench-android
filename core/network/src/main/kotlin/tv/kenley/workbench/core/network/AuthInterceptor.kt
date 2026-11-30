package tv.kenley.workbench.core.network

import java.io.IOException
import java.net.HttpURLConnection
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import tv.kenley.workbench.core.auth.AccessTokenProvider

/** Thrown, and turned into [ApiError.NotSignedIn], when a call needs a token and there is none. */
class NotSignedInException : IOException("Nobody is signed in")

/**
 * Adds the access token to each request. After a 401 it refreshes once and retries, unless another
 * call already refreshed (LLD 2, section 5). OkHttp calls this on its own threads, so blocking on
 * the token is fine.
 */
class AuthInterceptor(private val tokens: AccessTokenProvider) : Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response {
    val token = runBlocking { tokens.accessToken() } ?: throw NotSignedInException()
    val response = chain.proceed(chain.request().withToken(token))
    if (response.code != HttpURLConnection.HTTP_UNAUTHORIZED) return response
    response.close()
    val fresh = runBlocking { tokens.refreshAfterRejection(token) } ?: throw NotSignedInException()
    return chain.proceed(chain.request().withToken(fresh))
  }
}

private fun Request.withToken(token: String): Request =
  newBuilder().header("Authorization", "Bearer $token").build()
