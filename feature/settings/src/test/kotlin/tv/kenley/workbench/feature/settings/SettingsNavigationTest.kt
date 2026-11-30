package tv.kenley.workbench.feature.settings

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsNavigationTest {
  @Test
  fun settingsEntries_handleTheSettingsKey() {
    val entry = entryProvider<NavKey> { settingsEntries() }(SettingsKey)

    assertEquals(SettingsKey.toString(), entry.contentKey.toString())
  }
}
