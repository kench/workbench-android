package tv.kenley.workbench.feature.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardAction
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardNotice
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosStream
import tv.kenley.workbench.core.network.Uplink
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class DeviceCardsTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()

  private val clock = Clock.fixed(fetchedAt.plus(Duration.ofMinutes(10)), ZoneOffset.UTC)
  private val auth = FakeAuthRepository(signedIn)
  private val devices = FakeDeviceRepository(ApiResult.Success(emptyList()))
  private val detail =
    FakeDeviceDetailRepository(
      ApiResult.Success(location),
      ApiResult.Success(DeviceUplinks(emptyList(), null)),
    )
  private val status = DeviceStatusCard(auth, devices, detail, clock)
  private val locationCard = DeviceLocationCard(auth, devices, detail, clock)
  private val uplinksCard = DeviceUplinksCard(auth, devices, detail, clock)
  private val streamsCard = DeviceStreamsCard(auth, devices, detail, clock)

  private fun instance(size: CardSize = CardSize.Medium, typeId: String = DEVICE_STATUS.value) =
    CardInstance("i-1", typeId, mapOf(DEVICE_ID to "d-t-1"), size, label = "t-1")

  @Test
  fun templates_onePerDeviceTheyCanSee() = runTest {
    assertEquals(emptyList<CardTemplate>(), status.templates().first())
    devices.cache(listOf(device("t-1"), device("t-2")))

    assertEquals(
      listOf(
        CardTemplate(DEVICE_STREAMS, mapOf(DEVICE_ID to "d-t-1"), "t-1"),
        CardTemplate(DEVICE_STREAMS, mapOf(DEVICE_ID to "d-t-2"), "t-2"),
      ),
      streamsCard.templates().first(),
    )
    auth.state.value = AuthState.SignedOut()
    assertEquals(emptyList<CardTemplate>(), streamsCard.templates().first())
  }

  @Test
  fun templates_useTheDevicesName() = runTest {
    devices.cache(listOf(device("t-1").copy(name = "Orange Pi")))

    assertEquals(
      listOf(CardTemplate(DEVICE_STREAMS, mapOf(DEVICE_ID to "d-t-1"), "Orange Pi")),
      streamsCard.templates().first(),
    )
  }

  @Test
  fun status_findsTheDeviceAndCountsItsReports() = runTest {
    assertEquals(CardState.Loading, status.state(instance()).first())

    devices.cache(listOf(device("t-1")), error = ApiError.Offline)
    assertEquals(
      CardState.Ready(
        ForDevice("d-t-1", DeviceStatus(device("t-1"))),
        fetchedAt,
        CardNotice.Offline,
      ),
      status.state(instance()).first(),
    )

    detail.uplinksCache.value = Cached(uplinks(2), "person-1", fetchedAt, null)
    detail.streamsCache.value =
      Cached(streams(State.Live, State.Stopped), "person-1", fetchedAt, null)
    devices.cache(emptyList())
    assertEquals(
      CardState.Ready(ForDevice("d-t-1", DeviceStatus(null, 2, 1)), fetchedAt),
      status.state(instance()).first(),
    )

    auth.state.value = AuthState.SignedOut()
    assertEquals(CardState.Unavailable(CardNotice.NotSignedIn), status.state(instance()).first())
  }

  @Test
  fun reports_comeFromTheDevicesCache() = runTest {
    assertEquals(CardState.Loading, locationCard.state(instance()).first())
    detail.locationCache.value = Cached(location, "person-1", fetchedAt, ApiError.BadResponse)
    detail.uplinksCache.value = Cached(null, "person-1", null, ApiError.Offline)
    detail.streamsCache.value = Cached(streams(), "person-1", fetchedAt, null)

    assertEquals(
      CardState.Ready(ForDevice("d-t-1", location), fetchedAt, CardNotice.Failed),
      locationCard.state(instance()).first(),
    )
    assertEquals(CardState.Unavailable(CardNotice.Offline), uplinksCard.state(instance()).first())
    assertEquals(
      CardState.Ready(ForDevice("d-t-1", streams()), fetchedAt),
      streamsCard.state(instance()).first(),
    )
    assertEquals(R.string.devices_failed, streamsCard.noticeText(CardNotice.Failed))
  }

  @Test
  fun refresh_fetchesWhatTheCardShows() = runTest {
    status.refresh(instance(CardSize.Medium), force = false)
    status.refresh(instance(CardSize.Large), force = true)
    streamsCard.refresh(instance(), force = false)

    assertEquals(listOf(DeviceRepository.FRESH_FOR, Duration.ZERO), devices.maxAges)
    assertEquals(
      listOf(
        Triple("person-1", "d-t-1", Duration.ZERO),
        Triple("person-1", "d-t-1", DeviceRepository.FRESH_FOR),
      ),
      detail.refreshes,
    )

    auth.state.value = AuthState.SignedOut()
    status.refresh(instance(), force = true)
    locationCard.refresh(instance(), force = true)
    assertEquals(2, devices.maxAges.size)
    assertEquals(2, detail.refreshes.size)
  }

  @Test
  fun status_showsMoreAsItGrows_andOpensTheDevice() {
    val actions = mutableListOf<CardAction>()
    var size by mutableStateOf(CardSize.Small)
    var value by mutableStateOf(DeviceStatus(device("t-1"), uplinks = 2, liveStreams = 1))
    composeTestRule.setContent { status.Content(ForDevice("d-t-1", value), size) { actions += it } }

    composeTestRule.onNodeWithText("Scanner · Online").assertExists()
    composeTestRule.onNodeWithText("Helios 0.12.0").assertDoesNotExist()
    size = CardSize.Medium
    composeTestRule.onNodeWithText("Since 10 minutes ago").assertExists()
    composeTestRule.onNodeWithText("Helios 0.12.0").assertExists()
    composeTestRule.onNodeWithText("2 uplinks · 1 live stream").assertDoesNotExist()
    size = CardSize.Large
    composeTestRule.onNodeWithText("2 uplinks · 1 live stream").performClick()
    assertEquals(listOf<CardAction>(CardAction.Open(DeviceDetailKey("d-t-1"))), actions)

    value = DeviceStatus(null)
    composeTestRule.onNodeWithText("This device isn't in your account any more.").assertExists()
  }

  @Test
  fun streams_countLiveOnesWhenSmall() {
    var size by mutableStateOf(CardSize.Small)
    var value by mutableStateOf(streams(State.Live, State.Stopped))
    composeTestRule.setContent { streamsCard.Content(ForDevice("d-t-1", value), size) {} }

    composeTestRule.onNodeWithText("1 of 2 streams live").assertExists()
    value = streams()
    composeTestRule.onNodeWithText("No streams set up.").assertExists()
    value = streams(State.Live)
    size = CardSize.Medium
    composeTestRule.onNodeWithText("s-0").assertExists()
    composeTestRule.onNodeWithText("Start").assertDoesNotExist()
  }

  @Test
  fun locationAndUplinks_reuseTheDetailSections() {
    var card by mutableStateOf(0)
    composeTestRule.setContent {
      if (card == 0) locationCard.Content(ForDevice("d-t-1", location), CardSize.Medium) {}
      else uplinksCard.Content(ForDevice("d-t-1", uplinks(1)), CardSize.Large) {}
    }

    composeTestRule.onNodeWithText("GPS isn't running on this device.").assertExists()
    card = 1
    composeTestRule.onNodeWithText("wlan0", substring = true).assertExists()
  }

  private companion object {
    val location =
      DeviceLocation(
        gpsRunning = false,
        fix = null,
        lastFix = null,
        since = fetchedAt,
        satellitesUsed = null,
        satellitesVisible = null,
        reportedAt = null,
      )

    fun uplinks(count: Int) =
      DeviceUplinks(
        List(count) {
          Uplink("wlan$it", "wifi", "up", true, emptyList(), null, null, emptyList(), emptyList())
        },
        null,
      )

    fun streams(vararg states: State) =
      DeviceStreams(
        states.mapIndexed { index, state ->
          HeliosStream(
            id = "s-$index",
            wantedLive = state == State.Live,
            state = state,
            since = null,
            source = null,
            profile = null,
            destination = null,
            bitrateKbps = null,
            fps = null,
            activeLinks = null,
            lastError = null,
            recording = null,
          )
        },
      )
  }
}

private typealias State = HeliosStream.State
