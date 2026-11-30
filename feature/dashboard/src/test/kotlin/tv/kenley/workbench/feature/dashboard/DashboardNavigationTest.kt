package tv.kenley.workbench.feature.dashboard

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
class DashboardNavigationTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun dashboardKey_showsDashboard() {
    val entry = entryProvider<NavKey> { dashboardEntries() }(DashboardKey)

    composeTestRule.setContent { entry.Content() }

    composeTestRule.onNodeWithText("Dashboard").assertIsDisplayed()
    composeTestRule
      .onNodeWithText("Cards from your Helios devices will show up here.")
      .assertIsDisplayed()
  }
}
