package tv.kenley.workbench.core.network

import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Starts and stops a device's streams (the Control API's `StartStream` and `StopStream`). */
interface StreamControl {
  /**
   * Asks [deviceId] to start [streamId]. Success means the device accepted it, not that it's live.
   */
  suspend fun start(deviceId: String, streamId: String): ApiResult<Unit>

  /** Asks [deviceId] to stop [streamId]. */
  suspend fun stop(deviceId: String, streamId: String): ApiResult<Unit>
}

/**
 * A [StreamControl] for the Control API at [baseUrl], called with [client], like
 * [controlApiSource].
 */
fun controlApiStreams(baseUrl: String, client: OkHttpClient): StreamControl =
  HttpStreamControl(baseUrl, client, configured = true, Dispatchers.IO)

private val JSON = "application/json".toMediaType()
private const val ERROR_TYPE_HEADER = "X-Amzn-Errortype"

/**
 * Posts the change itself rather than through the generated client, and reads only the status: a
 * board's answer leaves out the cloud's `shadowVersion`, which the generated client requires. The
 * screen refreshes the streams afterwards anyway.
 */
internal class HttpStreamControl(
  private val baseUrl: String,
  private val client: Call.Factory,
  private val configured: Boolean,
  private val ioDispatcher: CoroutineDispatcher,
) : StreamControl {
  @Inject
  constructor(
    client: OkHttpClient,
    @HeliosControlConfigured configured: Boolean,
  ) : this(HELIOS_CONTROL_API_URL, client, configured, Dispatchers.IO)

  override suspend fun start(deviceId: String, streamId: String) =
    change(deviceId, streamId, "start")

  override suspend fun stop(deviceId: String, streamId: String) = change(deviceId, streamId, "stop")

  private suspend fun change(deviceId: String, streamId: String, action: String): ApiResult<Unit> {
    if (!configured) return ApiResult.Failure(ApiError.NotConfigured)
    val url =
      baseUrl
        .toHttpUrl()
        .newBuilder()
        .addPathSegments("v1/control/devices")
        .addPathSegment(deviceId)
        .addPathSegment("streams")
        .addPathSegment(streamId)
        .addPathSegment(action)
        .build()
    // A fresh token per tap: the API then treats a retried request as the same change.
    val body = """{"clientToken":"${UUID.randomUUID()}"}""".toRequestBody(JSON)
    return post(Request.Builder().url(url).post(body).build())
  }

  private suspend fun post(request: Request): ApiResult<Unit> =
    withContext(ioDispatcher) {
      try {
        client.newCall(request).execute().use { response ->
          if (response.isSuccessful) {
            ApiResult.Success(Unit)
          } else {
            val type = response.header(ERROR_TYPE_HEADER)?.substringBefore(':')
            ApiResult.Failure(ApiError.Http(response.code, type))
          }
        }
      } catch (expected: NotSignedInException) {
        ApiResult.Failure(ApiError.NotSignedIn)
      } catch (expected: IOException) {
        ApiResult.Failure(ApiError.Offline)
      }
    }
}
