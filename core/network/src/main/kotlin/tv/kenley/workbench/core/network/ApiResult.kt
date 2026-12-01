package tv.kenley.workbench.core.network

/** The outcome of an API call (LLD 2, section 7). Callers handle each [ApiError]. */
sealed interface ApiResult<out T> {
  data class Success<T>(val value: T) : ApiResult<T>

  data class Failure(val error: ApiError) : ApiResult<Nothing>
}

sealed interface ApiError {
  /** This build doesn't know where the API is yet. */
  data object NotConfigured : ApiError

  /** Nobody is signed in, or the session ended. */
  data object NotSignedIn : ApiError

  /** The request didn't reach the API, or its answer didn't come back. Worth retrying. */
  data object Offline : ApiError

  /** The API answered with an error. [type] is its `X-Amzn-Errortype`, if any. */
  data class Http(val status: Int, val type: String?) : ApiError

  /** The API's answer didn't match the contract. */
  data object BadResponse : ApiError
}
