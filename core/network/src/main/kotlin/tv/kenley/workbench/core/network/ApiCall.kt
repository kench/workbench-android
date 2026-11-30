package tv.kenley.workbench.core.network

import java.io.IOException
import kotlinx.serialization.SerializationException
import tv.kenley.workbench.contract.heliocontrol.infrastructure.ApiResponse
import tv.kenley.workbench.contract.heliocontrol.infrastructure.ClientException
import tv.kenley.workbench.contract.heliocontrol.infrastructure.Response
import tv.kenley.workbench.contract.heliocontrol.infrastructure.ServerException

private const val ERROR_TYPE_HEADER = "X-Amzn-Errortype"

/** Runs a generated client call and turns its exceptions into an [ApiResult]. */
internal suspend fun <T> apiCall(call: suspend () -> T): ApiResult<T> =
  try {
    ApiResult.Success(call())
  } catch (expected: NotSignedInException) {
    ApiResult.Failure(ApiError.NotSignedIn)
  } catch (expected: IOException) {
    ApiResult.Failure(ApiError.Offline)
  } catch (e: ClientException) {
    ApiResult.Failure(ApiError.Http(e.statusCode, errorType(e.response)))
  } catch (e: ServerException) {
    ApiResult.Failure(ApiError.Http(e.statusCode, errorType(e.response)))
  } catch (expected: SerializationException) {
    ApiResult.Failure(ApiError.BadResponse)
  }

private fun errorType(response: Response?): String? =
  (response as? ApiResponse<*>)
    ?.headers
    ?.entries
    ?.firstOrNull { it.key.equals(ERROR_TYPE_HEADER, ignoreCase = true) }
    ?.value
    ?.firstOrNull()
    // restJson1 may add the error's namespace after a colon.
    ?.substringBefore(':')
