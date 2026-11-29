package tv.kenley.workbench.ui.main

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.data.DataRepository
import tv.kenley.workbench.ui.theme.WorkbenchTheme

/** Robolectric UI tests for [MainScreen], so screens count toward coverage without a device. */
@RunWith(AndroidJUnit4::class)
class MainScreenTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun success_showsEveryItem() {
    composeTestRule.setContent { WorkbenchTheme { MainScreen(FAKE_DATA) } }
    FAKE_DATA.forEach { composeTestRule.onNodeWithText("Hello $it !").assertExists() }
    composeTestRule.onNodeWithText("OK").performClick()
  }

  @Test
  fun stateful_success_showsRepositoryData() {
    composeTestRule.setContent {
      MainScreen(
        onItemClick = {},
        viewModel = viewModel { viewModelWith(flow { emit(FAKE_DATA) }) },
      )
    }
    composeTestRule.onNodeWithText("Hello Sample1 !").assertExists()
  }

  @Test
  fun stateful_loading_showsNoItems() {
    composeTestRule.setContent {
      MainScreen(onItemClick = {}, viewModel = viewModel { viewModelWith(flow {}) })
    }
    composeTestRule.onNodeWithText("Hello Sample1 !").assertDoesNotExist()
  }

  @Test
  fun stateful_error_showsMessage() {
    composeTestRule.setContent {
      MainScreen(
        onItemClick = {},
        viewModel = viewModel { viewModelWith(flow { throw IllegalStateException("boom") }) },
      )
    }
    composeTestRule.onNodeWithText("Error loading data: boom").assertExists()
  }

  @Test
  fun stateful_defaultViewModel_showsSampleData() {
    composeTestRule.setContent { MainScreen(onItemClick = {}) }
    composeTestRule.onNodeWithText("Hello Android !").assertExists()
  }

  private fun viewModelWith(data: Flow<List<String>>) =
    MainScreenViewModel(
      object : DataRepository {
        override val data = data
      },
    )
}

private val FAKE_DATA = listOf("Sample1", "Sample2", "Sample3")
