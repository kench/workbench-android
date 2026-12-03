package tv.kenley.workbench.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import java.net.InetAddress
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.local.BoardSearch
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class LocalBoardsTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private val pocket =
    LocalBoard("pocket", "helios-pocket.local", 8080, listOf(InetAddress.getLoopbackAddress()))

  @Test
  fun viewModel_searchesWhileWatched_andStartsOverOnRequest() = runTest {
    val discovery = FakeBoardDiscovery()
    val viewModel =
      SettingsViewModel(FakeAuthRepository(), discovery, FakeBoardSessions(), testGlanceSettings())

    viewModel.boards.test {
      assertEquals(BoardSearch.Found(emptyList()), expectMostRecentItem())
      discovery.search.value = BoardSearch.Found(listOf(pocket))
      assertEquals(BoardSearch.Found(listOf(pocket)), awaitItem())

      // The new search finds the same boards, so the state doesn't change; it restarted, though.
      viewModel.searchAgain()
      assertEquals(2, discovery.started)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun section_showsEachState() {
    var state by mutableStateOf(LocalBoardsState())
    val actions = mutableListOf<BoardsAction>()
    composeTestRule.setContent {
      SettingsScreen(
        AuthState.SignedOut(),
        onAccountAction = {},
        boards = state,
        onBoardsAction = { actions += it },
      )
    }

    composeTestRule.onNodeWithText("Helios boards on this network").assertExists()
    composeTestRule.onNodeWithText("Looking for boards…").assertExists()

    state = LocalBoardsState(BoardSearch.Found(listOf(pocket)))
    composeTestRule.onNodeWithText("pocket").assertExists()
    composeTestRule.onNodeWithText("helios-pocket.local:8080").assertExists()

    state = LocalBoardsState(BoardSearch.Failed)
    composeTestRule.onNodeWithText("Couldn't search this network.").assertExists()
    composeTestRule.onNodeWithText("Search again").performClick()
    assertEquals(listOf(BoardsAction.SearchAgain), actions)

    state = LocalBoardsState(BoardSearch.Failed, needsPermission = true)
    composeTestRule
      .onNodeWithText(
        "To find boards on this network, Workbench needs the Nearby devices permission.",
      )
      .assertExists()
    composeTestRule.onNodeWithText("Allow").performClick()
    assertEquals(listOf(BoardsAction.SearchAgain, BoardsAction.AllowLocalNetwork), actions)
  }

  @Test
  fun route_listsTheBoardsItFinds() {
    val discovery = FakeBoardDiscovery()
    discovery.search.value = BoardSearch.Found(listOf(pocket))
    val viewModel =
      SettingsViewModel(FakeAuthRepository(), discovery, FakeBoardSessions(), testGlanceSettings())
    composeTestRule.setContent { SettingsRoute(viewModel = viewModel) }

    composeTestRule.onNodeWithText("helios-pocket.local:8080").assertExists()
  }
}
