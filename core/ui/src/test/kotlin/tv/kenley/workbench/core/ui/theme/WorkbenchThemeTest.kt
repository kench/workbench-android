package tv.kenley.workbench.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkbenchThemeTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun light_usesLightPrimary() {
    assertEquals(primaryLight, primaryFor(darkTheme = false, dynamicColor = false))
  }

  @Test
  fun dark_usesDarkPrimary() {
    assertEquals(primaryDark, primaryFor(darkTheme = true, dynamicColor = false))
  }

  @Test
  fun dynamicLight_renders() {
    assertNotEquals(Color.Unspecified, primaryFor(darkTheme = false, dynamicColor = true))
  }

  @Test
  fun dynamicDark_renders() {
    assertNotEquals(Color.Unspecified, primaryFor(darkTheme = true, dynamicColor = true))
  }

  private fun primaryFor(darkTheme: Boolean, dynamicColor: Boolean): Color {
    var primary = Color.Unspecified
    composeTestRule.setContent {
      WorkbenchTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
        primary = MaterialTheme.colorScheme.primary
      }
    }
    composeTestRule.waitForIdle()
    return primary
  }
}
