package tv.kenley.workbench.feature.settings

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.auth.AuthState.SignedOut.Reason
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun showsEachState() {
    val states =
      mapOf(
        AuthState.Loading to "Checking your sign-in…",
        AuthState.NotConfigured to "Sign-in isn't set up in this build yet.",
        AuthState.SignedOut() to "Sign in to see your Helios devices on the dashboard.",
        AuthState.SignedOut(Reason.SignInFailed) to
          "Sign-in didn't finish. Check your connection and try again.",
        AuthState.SignedOut(Reason.SessionExpired) to "Your session ended. Sign in again.",
        AuthState.SignedIn(Account("person-1", "Kenley")) to "Signed in as Kenley",
        AuthState.SignedIn(Account("person-1", null)) to "Signed in",
      )
    var state by mutableStateOf<AuthState>(AuthState.Loading)
    composeTestRule.setContent { SettingsScreen(state, onAccountAction = {}) }

    for ((authState, text) in states) {
      state = authState
      composeTestRule.onNodeWithText(text).assertIsDisplayed()
    }
  }

  @Test
  fun glanceSwitch_turnsTheSecondScreenOnAndOff() {
    val viewModel =
      SettingsViewModel(
        FakeAuthRepository(),
        FakeBoardDiscovery(),
        FakeBoardSessions(),
        testGlanceSettings(),
      )
    composeTestRule.setContent { SettingsRoute(viewModel = viewModel) }

    composeTestRule
      .onNodeWithText("Show on a second screen")
      .performScrollTo()
      .assertIsOff()
      .performClick()
    composeTestRule.waitUntil(5_000) { viewModel.glanceOnSecondScreen.value }
    composeTestRule.onNodeWithText("Show on a second screen").assertIsOn().performClick()
    composeTestRule.waitUntil(5_000) { !viewModel.glanceOnSecondScreen.value }
  }

  @Test
  fun route_signInAndOut_openTheBrowser() {
    val auth = FakeAuthRepository()
    val viewModel =
      SettingsViewModel(auth, FakeBoardDiscovery(), FakeBoardSessions(), testGlanceSettings())
    composeTestRule.setContent { SettingsRoute(viewModel = viewModel) }

    composeTestRule.onNodeWithText("Sign in").performClick()
    composeTestRule.waitForIdle()
    val shadow = shadowOf(composeTestRule.activity)
    assertEquals("sign-in", shadow.nextStartedActivityForResult.intent.action)

    auth.state.value = AuthState.SignedIn(Account("person-1", "Kenley"))
    composeTestRule.onNodeWithText("Sign out").performClick()
    composeTestRule.waitForIdle()
    assertEquals("sign-out", shadow.nextStartedActivityForResult.intent.action)
  }

  @Test
  fun route_signInResult_completesSignIn() {
    val auth = FakeAuthRepository()
    val viewModel =
      SettingsViewModel(auth, FakeBoardDiscovery(), FakeBoardSessions(), testGlanceSettings())
    composeTestRule.setContent { SettingsRoute(viewModel = viewModel) }

    composeTestRule.onNodeWithText("Sign in").performClick()
    composeTestRule.waitForIdle()
    val shadow = shadowOf(composeTestRule.activity)
    val started = shadow.nextStartedActivityForResult
    shadow.receiveResult(started.intent, Activity.RESULT_OK, Intent("done"))
    composeTestRule.waitForIdle()

    assertEquals("done", auth.completed.single()?.action)
  }
}
