package tv.kenley.workbench.feature.dashboard

import android.text.format.DateUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.HeliosDevice
import tv.kenley.workbench.core.testing.MainDispatcherRule
import tv.kenley.workbench.feature.dashboard.DevicesCardState.Notice

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()

  @Test
  fun devicesCard_showsEachState() {
    val states =
      mapOf(
        DevicesCardState(refreshing = true) to "Loading your devices…",
        DevicesCardState(notice = Notice.NotSignedIn) to
          "Sign in from Settings to see your devices.",
        DevicesCardState(notice = Notice.SessionExpired) to
          "Your session ended. Sign in again from Settings to update your devices.",
        DevicesCardState(notice = Notice.NotConfigured) to "Helios isn't set up in this build yet.",
        DevicesCardState(notice = Notice.Offline) to
          "Couldn't reach Helios. Check your connection.",
        DevicesCardState(notice = Notice.Failed) to "Helios didn't answer as expected.",
        DevicesCardState(emptyList()) to "No devices yet.",
        DevicesCardState(emptyList(), refreshing = true) to "Updating…",
      )
    var state by mutableStateOf(DevicesCardState())
    composeTestRule.setContent {
      DashboardScreen(devices = state, onRetryDevices = {}, onOpenDevice = {})
    }

    composeTestRule.onNodeWithText("Dashboard").assertIsDisplayed()
    composeTestRule.onNodeWithText("Helios devices").assertIsDisplayed()
    for ((cardState, text) in states) {
      state = cardState
      composeTestRule.onNodeWithText(text).assertIsDisplayed()
    }
  }

  @Test
  fun devicesCard_listsDevicesAndWhenTheyWereUpdated() {
    val clock = Clock.fixed(fetchedAt.plus(Duration.ofMinutes(5)), ZoneOffset.UTC)
    val devices =
      DevicesCardState(
        listOf(
          device("t-online"),
          device("t-offline", connected = false, role = HeliosDevice.Role.Transcoder),
          device("t-disabled", enabled = false),
          device("t-unknown", connected = null, role = HeliosDevice.Role.Unknown),
        ),
        updatedAt = fetchedAt,
        notice = Notice.Offline,
      )
    val opened = mutableListOf<String>()
    composeTestRule.setContent {
      DevicesCard(state = devices, onRetry = {}, onOpenDevice = { opened += it }, clock = clock)
    }

    val updated =
      DateUtils.getRelativeTimeSpanString(
        fetchedAt.toEpochMilli(),
        clock.millis(),
        DateUtils.MINUTE_IN_MILLIS,
      )
    for (text in
      listOf(
        "Couldn't reach Helios. Check your connection.",
        "Retry",
        "1 of 4 devices online",
        "t-online",
        "Online",
        "Offline",
        "Disabled",
        "Not known",
        "Transcoder",
        "Other",
        "Updated $updated",
      )) {
      // The card is taller than Robolectric's window, so check presence, not visibility.
      composeTestRule.onNodeWithText(text).assertExists()
    }
    composeTestRule.onNodeWithText("t-offline").performClick()
    assertEquals(listOf("d-t-offline"), opened)
  }

  @Test
  fun route_retriesAfterAFailure() {
    val repository = FakeDeviceRepository(ApiResult.Failure(ApiError.Offline))
    val viewModel = DashboardViewModel(FakeAuthRepository(), repository)
    composeTestRule.setContent { DashboardRoute(onOpenDevice = {}, viewModel = viewModel) }

    composeTestRule
      .onNodeWithText("Couldn't reach Helios. Check your connection.")
      .assertIsDisplayed()
    repository.result = ApiResult.Success(listOf(device("t-1")))
    composeTestRule.onNodeWithText("Retry").performClick()

    composeTestRule.onNodeWithText("1 of 1 device online").assertIsDisplayed()
    assertEquals(2, repository.owners.size)
  }
}
