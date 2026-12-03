package tv.kenley.workbench.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import java.net.InetAddress
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.local.BoardAccess
import tv.kenley.workbench.core.local.BoardSearch
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class BoardSignInTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private val pocket =
    LocalBoard("pocket", "helios-pocket.local", 8080, listOf(InetAddress.getLoopbackAddress()))

  @Test
  fun viewModel_checksEachBoardOnce_thenSignsInAndForgets() = runTest {
    val discovery = FakeBoardDiscovery()
    val sessions = FakeBoardSessions(checked = BoardAccess.WrongPassword)
    val viewModel =
      SettingsViewModel(FakeAuthRepository(), discovery, sessions, testGlanceSettings())

    viewModel.boards.test {
      discovery.search.value = BoardSearch.Found(listOf(pocket))
      discovery.search.value = BoardSearch.Found(listOf(pocket.copy(port = 8081)))
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(mapOf("pocket" to BoardAccess.WrongPassword), viewModel.access.value)

    viewModel.signIn(pocket, "s3cretpw")
    assertEquals(BoardAccess.SignedIn, viewModel.access.value["pocket"])
    viewModel.forget(pocket)
    assertEquals(BoardAccess.NoPassword, viewModel.access.value["pocket"])
    sessions.checked = BoardAccess.Unreachable
    viewModel.check(pocket)
    assertEquals(BoardAccess.Unreachable, viewModel.access.value["pocket"])

    assertEquals(
      listOf("check pocket", "signIn pocket s3cretpw", "forget pocket", "check pocket"),
      sessions.calls,
    )
  }

  @Test
  fun rows_showEachAccessAndOfferTheRightAction() {
    var access by mutableStateOf<BoardAccess?>(null)
    val actions = mutableListOf<BoardsAction>()
    composeTestRule.setContent {
      SettingsScreen(
        AuthState.SignedOut(),
        onAccountAction = {},
        boards =
          LocalBoardsState(
            BoardSearch.Found(listOf(pocket)),
            access = access?.let { mapOf("pocket" to it) } ?: emptyMap(),
          ),
        onBoardsAction = { actions += it },
      )
    }

    val texts =
      listOf(
        null to "Checking…",
        BoardAccess.NoPassword to "Sign in with the board's console password.",
        BoardAccess.WrongPassword to "The board didn't accept the password.",
        BoardAccess.Wait(4) to "Too many wrong passwords. Try again in 4 s.",
        BoardAccess.Wait(null) to "Too many wrong passwords. Wait, then try again.",
        BoardAccess.Failed(500) to "The board answered with HTTP 500.",
        BoardAccess.Unreachable to "Couldn't reach the board.",
        BoardAccess.SignedIn to "Signed in",
      )
    for ((state, text) in texts) {
      access = state
      composeTestRule.onNodeWithText(text).assertExists()
    }

    composeTestRule.onNodeWithText("Forget password").performClick()
    access = BoardAccess.Unreachable
    composeTestRule.onNodeWithText("Try again").performClick()
    assertEquals(listOf(BoardsAction.Forget(pocket), BoardsAction.Check(pocket)), actions)
  }

  @Test
  fun passwordDialog_signsInWithWhatWasTyped_orCancels() {
    val actions = mutableListOf<BoardsAction>()
    composeTestRule.setContent {
      SettingsScreen(
        AuthState.SignedIn(Account("person-1", "Kenley")),
        onAccountAction = {},
        boards =
          LocalBoardsState(
            BoardSearch.Found(listOf(pocket)),
            access = mapOf("pocket" to BoardAccess.NoPassword),
          ),
        onBoardsAction = { actions += it },
      )
    }
    val inDialog = hasAnyAncestor(isDialog())

    composeTestRule.onNodeWithText("Sign in").performClick()
    composeTestRule.onNodeWithText("Sign in to pocket").assertExists()
    composeTestRule.onNode(hasText("Cancel") and inDialog).performClick()
    composeTestRule.onNodeWithText("Sign in to pocket").assertDoesNotExist()

    composeTestRule.onNodeWithText("Sign in").performClick()
    composeTestRule.onNode(hasSetTextAction() and inDialog).performTextInput("s3cretpw")
    composeTestRule.onNode(hasText("Sign in") and inDialog).performClick()

    assertEquals(listOf(BoardsAction.SignIn(pocket, "s3cretpw")), actions)
  }
}
