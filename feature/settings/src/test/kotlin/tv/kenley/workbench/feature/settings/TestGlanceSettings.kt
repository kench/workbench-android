package tv.kenley.workbench.feature.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import tv.kenley.workbench.core.datastore.GlanceSettings

/** Glance settings in a DataStore of their own, in a new temporary folder. */
fun testGlanceSettings(): GlanceSettings {
  val folder = createTempDirectory("glance").toFile().apply { deleteOnExit() }
  return GlanceSettings(
    PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
      File(folder, "test.preferences_pb")
    },
  )
}
