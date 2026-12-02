package tv.kenley.workbench

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tv.kenley.workbench.core.testing.BACKGROUND_WORK_TIMEOUT_MILLIS

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
  @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun phone_opensTheCounterToolAndGoesBack() {
    composeTestRule
      .onNodeWithTag(navigationTestTag(TopLevelDestination.DASHBOARD))
      .assertIsSelected()
    // The card waits for the saved session and the cache, which load off the main thread.
    composeTestRule.waitUntil(BACKGROUND_WORK_TIMEOUT_MILLIS) {
      composeTestRule
        .onAllNodesWithText("Sign in from Settings to see your devices.")
        .fetchSemanticsNodes()
        .isNotEmpty()
    }

    composeTestRule.onNodeWithTag(navigationTestTag(TopLevelDestination.TOOLS)).performClick()
    composeTestRule.onNodeWithText("Counter").performClick()
    composeTestRule.onNodeWithText("Add one").performClick()
    // The count is saved and read back through DataStore, off the main thread.
    composeTestRule.waitUntil(BACKGROUND_WORK_TIMEOUT_MILLIS) {
      composeTestRule.onAllNodesWithText("1").fetchSemanticsNodes().isNotEmpty()
    }

    pressBack()
    composeTestRule.onNodeWithText("Counter").assertIsDisplayed()

    pressBack()
    composeTestRule
      .onNodeWithTag(navigationTestTag(TopLevelDestination.DASHBOARD))
      .assertIsSelected()
  }

  @Test
  @Config(qualifiers = "w1024dp-h640dp")
  fun widePanel_switchesToSettings() {
    composeTestRule.onNodeWithTag(navigationTestTag(TopLevelDestination.SETTINGS)).performClick()

    composeTestRule
      .onNodeWithTag(navigationTestTag(TopLevelDestination.SETTINGS))
      .assertIsSelected()
    composeTestRule
      .onNodeWithText("Sign in to see your Helios devices on the dashboard.")
      .assertIsDisplayed()
  }

  private fun pressBack() {
    composeTestRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
  }
}
