package tv.kenley.workbench

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.data.DeviceRefreshScheduler
import tv.kenley.workbench.core.local.BoardPasswords

@HiltAndroidApp
class WorkbenchApplication : Application(), Configuration.Provider {
  @Inject lateinit var workerFactory: HiltWorkerFactory
  @Inject lateinit var deviceRefresh: DeviceRefreshScheduler
  @Inject lateinit var boardPasswords: BoardPasswords

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

  override fun onCreate() {
    super.onCreate()
    // Background refresh (LLD 2, section 9): periodic while signed in, and on each return.
    val process = ProcessLifecycleOwner.get()
    process.lifecycle.addObserver(deviceRefresh)
    process.lifecycleScope.launch { deviceRefresh.schedule() }
    // Passwords seeded over ADB (scripts/seed-board-passwords.sh) go into the encrypted store at
    // once, so they don't sit on disk in the clear.
    process.lifecycleScope.launch { boardPasswords.importSeed() }
  }
}
