package tv.kenley.workbench

import androidx.hilt.work.HiltWorkerFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The real application, rather than Hilt's test one, so its own set-up runs. */
@RunWith(AndroidJUnit4::class)
@Config(application = WorkbenchApplication::class)
class WorkbenchApplicationTest {
  @Test
  fun startsWorkManagerWithHiltsWorkers() {
    val app = ApplicationProvider.getApplicationContext<WorkbenchApplication>()

    assertTrue(app.workManagerConfiguration.workerFactory is HiltWorkerFactory)
    // The manifest turns off the default start-up, so this uses the configuration above.
    WorkManager.getInstance(app)
  }
}
