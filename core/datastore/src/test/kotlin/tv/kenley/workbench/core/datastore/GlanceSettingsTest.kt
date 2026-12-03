package tv.kenley.workbench.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GlanceSettingsTest {
  @get:Rule val folder = TemporaryFolder()

  @Test
  fun secondScreen_isOffUntilTurnedOn() = runTest {
    val settings =
      GlanceSettings(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
          File(folder.root, "test.preferences_pb")
        },
      )
    assertFalse(settings.onSecondScreen.first())

    settings.setOnSecondScreen(true)
    assertTrue(settings.onSecondScreen.first())
    settings.setOnSecondScreen(false)
    assertFalse(settings.onSecondScreen.first())
  }
}
