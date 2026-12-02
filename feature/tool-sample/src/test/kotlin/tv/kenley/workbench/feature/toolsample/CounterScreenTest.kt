package tv.kenley.workbench.feature.toolsample

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import tv.kenley.workbench.core.testing.BACKGROUND_WORK_TIMEOUT_MILLIS
import tv.kenley.workbench.core.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CounterScreenTest {
  @get:Rule val composeTestRule = createComposeRule()
  @get:Rule val mainDispatcherRule = MainDispatcherRule()
  @get:Rule val folder = TemporaryFolder()

  private val dataStoreScope = TestScope(UnconfinedTestDispatcher())

  @After
  fun tearDown() {
    dataStoreScope.cancel()
  }

  @Test
  fun buttons_callTheirActions() {
    val calls = mutableListOf<String>()
    composeTestRule.setContent {
      CounterScreen(
        count = 7,
        onIncrement = { calls += "increment" },
        onDecrement = { calls += "decrement" },
        onReset = { calls += "reset" },
      )
    }

    composeTestRule.onNodeWithText("7").assertIsDisplayed()
    composeTestRule.onNodeWithText("Add one").performClick()
    composeTestRule.onNodeWithText("Subtract one").performClick()
    composeTestRule.onNodeWithText("Reset").performClick()

    assertEquals(listOf("increment", "decrement", "reset"), calls)
  }

  @Test
  fun route_showsAndChangesTheStoredCount() {
    val viewModel = CounterViewModel(CounterRepository(testDataStore(folder, dataStoreScope)))
    composeTestRule.setContent { CounterRoute(viewModel = viewModel) }

    waitForText("0")
    composeTestRule.onNodeWithText("Add one").performClick()
    composeTestRule.onNodeWithText("Add one").performClick()
    waitForText("2")
  }

  // DataStore writes finish off the main thread, so wait for the count to arrive.
  private fun waitForText(text: String) {
    composeTestRule.waitUntil(BACKGROUND_WORK_TIMEOUT_MILLIS) {
      composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
  }
}
