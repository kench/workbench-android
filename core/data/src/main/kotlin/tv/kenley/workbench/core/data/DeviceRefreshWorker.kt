package tv.kenley.workbench.core.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult

/**
 * Refreshes the signed-in person's devices in the background (LLD 2, section 9). It does nothing
 * when nobody is signed in, and skips a cache that's under [DeviceRepository.FRESH_FOR] old.
 */
@HiltWorker
internal class DeviceRefreshWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val auth: AuthRepository,
  private val repository: DeviceRepository,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val state = auth.state.first { it != AuthState.Loading }
    val owner = (state as? AuthState.SignedIn)?.account?.subject ?: return Result.success()
    return when (val result = repository.refresh(owner, DeviceRepository.FRESH_FOR)) {
      is ApiResult.Success -> Result.success()
      // The error is in the cache for the card either way. Only a passing problem is retried.
      is ApiResult.Failure -> if (result.error.isTransient) Result.retry() else Result.success()
    }
  }
}

private const val TOO_MANY_REQUESTS = 429
private const val SERVER_ERRORS = 500

private val ApiError.isTransient: Boolean
  get() =
    this == ApiError.Offline ||
      (this is ApiError.Http && (status == TOO_MANY_REQUESTS || status >= SERVER_ERRORS))
