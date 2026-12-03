package tv.kenley.workbench.feature.settings

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val auth = FakeAuthRepository()
  private val viewModel =
    SettingsViewModel(auth, FakeBoardDiscovery(), FakeBoardSessions(), testGlanceSettings())

  @Test
  fun exposesTheAuthState() {
    assertSame(auth.state, viewModel.authState)
  }

  @Test
  fun signInAndOut_launchTheBrowser() = runTest {
    viewModel.launches.test {
      viewModel.signIn()
      assertEquals(AuthLaunch.SignIn(auth.signInIntent!!), awaitItem())
      viewModel.signOut()
      assertEquals(AuthLaunch.SignOut(auth.signOutIntent!!), awaitItem())
      assertEquals(1, auth.signOuts)
    }
  }

  @Test
  fun nothingToLaunch_launchesNothing() = runTest {
    auth.signInIntent = null
    auth.signOutIntent = null

    viewModel.launches.test {
      viewModel.signIn()
      viewModel.signOut()
      expectNoEvents()
    }
  }

  @Test
  fun onSignInResult_completesSignIn() {
    val result = Intent("result")

    viewModel.onSignInResult(result)

    assertEquals(listOf<Intent?>(result), auth.completed)
  }
}
