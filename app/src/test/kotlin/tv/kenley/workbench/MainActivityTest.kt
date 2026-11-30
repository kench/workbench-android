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
    composeTestRule
      .onNodeWithText("Cards from your Helios devices will show up here.")
      .assertIsDisplayed()

    composeTestRule.onNodeWithTag(navigationTestTag(TopLevelDestination.TOOLS)).performClick()
    composeTestRule.onNodeWithText("Counter").performClick()
    composeTestRule.onNodeWithText("Add one").performClick()
    composeTestRule.waitUntil {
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
      .onNodeWithText("Theme, sign-in and glance screen settings will show up here.")
      .assertIsDisplayed()
  }

  private fun pressBack() {
    composeTestRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
  }
}
