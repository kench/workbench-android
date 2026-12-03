package tv.kenley.workbench.core.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class GlanceWindowTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun smallSquareWindows_areGlance() {
    // The razr 2024's cover screen: 1056 x 1066 px at 360 dpi.
    assertTrue(isGlanceWindow(469f, 474f))
    assertTrue(isGlanceWindow(300f, 380f))
    // Its inner screen, the M500 and a narrow Quest panel aren't.
    assertFalse(isGlanceWindow(411f, 1003f))
    assertFalse(isGlanceWindow(320f, 470f))
    assertFalse(isGlanceWindow(480f, 470f))
    assertFalse(isGlanceWindow(0f, 0f))
  }

  @Test
  @Config(qualifiers = "w469dp-h474dp")
  fun coverScreen_isGlance() {
    assertEquals(true, current())
  }

  @Test
  @Config(qualifiers = "w411dp-h891dp")
  fun phone_isNot() {
    assertEquals(false, current())
  }

  private fun current(): Boolean? {
    var glance: Boolean? = null
    composeTestRule.setContent { glance = currentWindowIsGlance() }
    composeTestRule.waitForIdle()
    return glance
  }
}
