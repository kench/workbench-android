package tv.kenley.workbench.core.data

import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState

/**
 * Schedules [DeviceRefreshWorker] (LLD 2, section 9): every 15 minutes while someone is signed in,
 * and once more each time the app comes to the foreground. Observe the process lifecycle with it,
 * and collect [schedule] for as long as the app runs.
 */
@Singleton
class DeviceRefreshScheduler
@Inject
internal constructor(
  @ApplicationContext private val context: Context,
  private val auth: AuthRepository,
) : DefaultLifecycleObserver {
  // Looked up on use: WorkManager reads its worker factory from the application, which Hilt may
  // still be injecting when this is created.
  private val workManager: WorkManager
    get() = WorkManager.getInstance(context)

  /** Keeps the periodic refresh scheduled while someone is signed in, and cancels it otherwise. */
  suspend fun schedule() {
    auth.state
      .filter { it != AuthState.Loading }
      .map { it is AuthState.SignedIn }
      .distinctUntilChanged()
      .collect { signedIn -> if (signedIn) schedulePeriodic() else cancel() }
  }

  /** Refreshes soon after the app comes to the foreground, if the cache is getting old. */
  override fun onStart(owner: LifecycleOwner) {
    val state = auth.state.value
    // While the session loads, the worker waits for it.
    if (state !is AuthState.SignedIn && state != AuthState.Loading) return
    val request =
      OneTimeWorkRequestBuilder<DeviceRefreshWorker>()
        .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        .setConstraints(online)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF)
        .build()
    workManager.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, request)
  }

  private fun schedulePeriodic() {
    val request =
      PeriodicWorkRequestBuilder<DeviceRefreshWorker>(EVERY)
        .setConstraints(online)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF)
        .build()
    workManager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
  }

  private fun cancel() {
    workManager.cancelUniqueWork(PERIODIC)
    workManager.cancelUniqueWork(NOW)
  }

  internal companion object {
    const val PERIODIC = "device-refresh"
    const val NOW = "device-refresh-now"
    val EVERY: Duration = Duration.ofMinutes(15)
    val BACKOFF: Duration = Duration.ofSeconds(30)
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
  }
}
