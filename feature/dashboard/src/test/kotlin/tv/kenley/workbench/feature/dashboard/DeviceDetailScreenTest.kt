package tv.kenley.workbench.feature.dashboard

import android.text.format.DateUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.GpsFix
import tv.kenley.workbench.core.network.Uplink
import tv.kenley.workbench.core.testing.MainDispatcherRule
import tv.kenley.workbench.feature.dashboard.DevicesCardState.Notice

@RunWith(AndroidJUnit4::class)
class DeviceDetailScreenTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()

  private val clock = Clock.fixed(fetchedAt.plus(Duration.ofMinutes(5)), ZoneOffset.UTC)

  private fun relative(time: Instant) =
    DateUtils.getRelativeTimeSpanString(
      time.toEpochMilli(),
      clock.millis(),
      DateUtils.MINUTE_IN_MILLIS,
    )

  @Test
  fun showsAFixAndEveryKindOfUplink() {
    var refreshes = 0
    composeTestRule.setContent {
      DeviceDetailScreen(
        DeviceDetailState(
          deviceId = "d-t-1",
          device = device("t-1"),
          location = CacheView(FIXED, fetchedAt),
          uplinks = CacheView(UPLINKS, fetchedAt),
          canRefresh = true,
        ),
        onRefresh = { refreshes++ },
        clock = clock,
      )
    }

    for (text in
      listOf(
        "t-1",
        "Scanner · Online",
        "3D fix",
        "12.50000, -98.50000",
        "Within about 4 m",
        "Altitude 2240 m",
        "Speed 5.4 km/h",
        "9 of 14 satellites in use",
        "eth0 (Ethernet)",
        "Down",
        "wlan0 (Wi-Fi)",
        "Up",
        "Network Bench, -38 dBm",
        "192.168.5.12/24, 10.0.0.2/8",
        "Bonded in bond",
        "Standby in bond: shares a public address with eth1",
        "Standby in bond2",
        "In bond3",
        "wwan0 (Cellular)",
        "Dormant",
        "Network Phone",
        "tun0 (Virtual)",
        "weird",
        "x0 (Other)",
      )) {
      composeTestRule.onNodeWithText(text).assertExists()
    }
    // One for each report.
    composeTestRule.onAllNodesWithText("Updated ${relative(fetchedAt)}").assertCountEquals(2)
    composeTestRule.onNodeWithText("Refresh").performClick()
    assertEquals(1, refreshes)
  }

  @Test
  fun showsEachLocationState() {
    val since = fetchedAt.minus(Duration.ofMinutes(10))
    val noFix = DeviceLocation(true, null, null, since, null, null, null)
    val lastFix = GpsFix(GpsFix.Mode.TwoD, null, 12.3, -98.7, null, null, null)
    val states =
      mapOf(
        noFix to listOf("No GPS fix yet."),
        noFix.copy(gpsRunning = false) to listOf("GPS isn't running on this device."),
        noFix.copy(lastFix = lastFix) to
          listOf("GPS fix lost ${relative(since)}", "Last known: 12.30000, -98.70000"),
        noFix.copy(fix = lastFix.copy(latitude = null)) to listOf("2D fix"),
        noFix.copy(fix = lastFix.copy(mode = GpsFix.Mode.Unknown, longitude = null)) to
          listOf("GPS fix"),
      )
    var state by mutableStateOf(DeviceDetailState("d-1"))
    composeTestRule.setContent { DeviceDetailScreen(state, onRefresh = {}, clock = clock) }

    for ((location, texts) in states) {
      state = DeviceDetailState("d-1", location = CacheView(location, fetchedAt))
      texts.forEach { composeTestRule.onNodeWithText(it).assertExists() }
    }
  }

  @Test
  fun showsLoadingNoticesAndProgress() {
    var state by mutableStateOf(DeviceDetailState("d-1", refreshing = true, canRefresh = true))
    composeTestRule.setContent { DeviceDetailScreen(state, onRefresh = {}, clock = clock) }
    composeTestRule.onNodeWithText("Reading from the board", substring = true).assertDoesNotExist()

    // The ID stands in for a device that isn't in the cached list.
    composeTestRule.onNodeWithText("d-1").assertExists()
    composeTestRule.onNodeWithText("Updating…").assertIsNotEnabled()
    state =
      DeviceDetailState(
        "d-1",
        location = CacheView(notice = Notice.SessionExpired),
        uplinks = CacheView(DeviceUplinks(emptyList(), null), fetchedAt, Notice.Failed),
      )
    composeTestRule
      .onNodeWithText("Your session ended. Sign in again from Settings to update your devices.")
      .assertExists()
    composeTestRule.onNodeWithText("Helios didn't answer as expected.").assertExists()
    composeTestRule.onNodeWithText("No network interfaces reported.").assertExists()

    state = state.copy(board = "helios-pocket.local")
    composeTestRule
      .onNodeWithText("Reading from the board on this network, helios-pocket.local")
      .assertExists()
  }

  @Test
  fun route_loadsTheDevice() {
    val auth = FakeAuthRepository()
    val devices =
      FakeDeviceRepository(ApiResult.Success(emptyList())).apply { cache(listOf(device("t-1"))) }
    val reports = FakeDeviceDetailRepository(ApiResult.Success(FIXED), ApiResult.Success(UPLINKS))
    val viewModel = DeviceDetailViewModel("d-t-1", auth, devices, reports)
    composeTestRule.setContent {
      DeviceDetailRoute(DeviceDetailKey("d-t-1"), viewModel = viewModel)
    }

    composeTestRule.onNodeWithText("t-1").assertExists()
    composeTestRule.onNodeWithText("3D fix").assertExists()
  }

  private companion object {
    val FIXED =
      DeviceLocation(
        gpsRunning = true,
        fix = GpsFix(GpsFix.Mode.ThreeD, fetchedAt, 12.5, -98.5, 2240.0, 1.5, 4.2),
        lastFix = null,
        since = fetchedAt,
        satellitesUsed = 9,
        satellitesVisible = 14,
        reportedAt = fetchedAt,
      )

    val UPLINKS =
      DeviceUplinks(
        listOf(
          Uplink(
            "eth0",
            "ethernet",
            "down",
            false,
            emptyList(),
            null,
            null,
            emptyList(),
            emptyList(),
          ),
          Uplink(
            "wlan0",
            "wifi",
            "up",
            true,
            listOf("192.168.5.12/24", "10.0.0.2/8"),
            "Bench",
            -38,
            listOf(
              Uplink.Bond("bond", Uplink.Bond.State.Bonded),
              Uplink.Bond("bond", Uplink.Bond.State.Standby),
              Uplink.Bond("bond3", Uplink.Bond.State.Unknown),
            ),
            listOf("eth1"),
          ),
          Uplink(
            "wwan0",
            "cellular",
            "dormant",
            null,
            emptyList(),
            "Phone",
            null,
            listOf(Uplink.Bond("bond2", Uplink.Bond.State.Standby)),
            emptyList(),
          ),
          Uplink(
            "tun0",
            "virtual",
            "weird",
            null,
            emptyList(),
            null,
            null,
            emptyList(),
            emptyList(),
          ),
          Uplink("x0", "can", "testing", null, emptyList(), null, null, emptyList(), emptyList()),
        ),
        fetchedAt,
      )
  }
}
