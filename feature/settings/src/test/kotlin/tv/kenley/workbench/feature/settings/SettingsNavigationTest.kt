package tv.kenley.workbench.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsNavigationTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun settingsKey_showsSettings() {
    val entry = entryProvider<NavKey> { settingsEntries() }(SettingsKey)

    composeTestRule.setContent { entry.Content() }

    composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
  }
}
