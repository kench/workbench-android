package tv.kenley.workbench.feature.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.HeliosDevice
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()

  @Test
  fun devicesCard_showsEachState() {
    val states =
      mapOf(
        DevicesCardState.Loading to "Loading your devices…",
        DevicesCardState.NotSignedIn to "Sign in from Settings to see your devices.",
        DevicesCardState.NotConfigured to "Helios isn't set up in this build yet.",
        DevicesCardState.Failed(offline = true) to "Couldn't reach Helios. Check your connection.",
        DevicesCardState.Failed(offline = false) to "Helios didn't answer as expected.",
        DevicesCardState.Devices(emptyList()) to "No devices yet.",
      )
    var state by mutableStateOf<DevicesCardState>(DevicesCardState.Loading)
    composeTestRule.setContent { DashboardScreen(devices = state, onRetryDevices = {}) }

    composeTestRule.onNodeWithText("Dashboard").assertIsDisplayed()
    composeTestRule.onNodeWithText("Helios devices").assertIsDisplayed()
    for ((cardState, text) in states) {
      state = cardState
      composeTestRule.onNodeWithText(text).assertIsDisplayed()
    }
  }

  @Test
  fun devicesCard_listsDevices() {
    val devices =
      DevicesCardState.Devices(
        listOf(
          device("t-online"),
          device("t-offline", connected = false, role = HeliosDevice.Role.Transcoder),
          device("t-disabled", enabled = false),
          device("t-unknown", connected = null, role = HeliosDevice.Role.Unknown),
        ),
      )
    composeTestRule.setContent { DevicesCard(state = devices, onRetry = {}) }

    for (text in
      listOf(
        "1 of 4 devices online",
        "t-online",
        "Online",
        "Offline",
        "Disabled",
        "Not known",
        "Transcoder",
        "Other",
      )) {
      composeTestRule.onNodeWithText(text).assertIsDisplayed()
    }
  }

  @Test
  fun route_retriesAfterAFailure() {
    val repository = FakeDeviceRepository(ApiResult.Failure(ApiError.Offline))
    val viewModel = DashboardViewModel(FakeAuthRepository(), repository)
    composeTestRule.setContent { DashboardRoute(viewModel = viewModel) }

    composeTestRule
      .onNodeWithText("Couldn't reach Helios. Check your connection.")
      .assertIsDisplayed()
    repository.result = ApiResult.Success(listOf(device("t-1")))
    composeTestRule.onNodeWithText("Retry").performClick()

    composeTestRule.onNodeWithText("1 of 1 device online").assertIsDisplayed()
    assertEquals(2, repository.calls)
  }
}
