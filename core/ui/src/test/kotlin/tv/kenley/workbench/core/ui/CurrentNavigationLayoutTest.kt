package tv.kenley.workbench.core.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class CurrentNavigationLayoutTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun phonePortrait_isBar() {
    assertEquals(NavigationLayout.BAR, currentLayout())
  }

  @Test
  @Config(qualifiers = "w1024dp-h640dp")
  fun wideWindow_isRail() {
    assertEquals(NavigationLayout.RAIL, currentLayout())
  }

  private fun currentLayout(): NavigationLayout? {
    var layout: NavigationLayout? = null
    composeTestRule.setContent { layout = currentNavigationLayout() }
    composeTestRule.waitForIdle()
    return layout
  }
}
