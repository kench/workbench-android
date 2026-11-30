package tv.kenley.workbench.core.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkbenchScreenTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun showsTitleAndContent() {
    composeTestRule.setContent { WorkbenchScreen(title = "Title") { Text("Body") } }

    composeTestRule.onNodeWithText("Title").assertIsDisplayed()
    composeTestRule.onNodeWithText("Body").assertIsDisplayed()
  }
}
