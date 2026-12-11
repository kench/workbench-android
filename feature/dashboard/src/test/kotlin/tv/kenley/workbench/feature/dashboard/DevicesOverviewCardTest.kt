package tv.kenley.workbench.feature.dashboard

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardAction
import tv.kenley.workbench.core.card.CardNotice
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class DevicesOverviewCardTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()

  private val auth = FakeAuthRepository(AuthState.Loading)
  private val devices = FakeDeviceRepository(ApiResult.Success(emptyList()))
  private val card = DevicesOverviewCard(auth, devices)
  private val instance = DEFAULT_LAYOUT.single()

  private suspend fun state() = card.state(instance).first()

  @Test
  fun followsTheSignInAndTheCache() = runTest {
    assertEquals(CardState.Loading, state())
    auth.state.value = AuthState.NotConfigured
    assertEquals(CardState.Unavailable(CardNotice.NotConfigured), state())
    auth.state.value = AuthState.SignedOut()
    assertEquals(CardState.Unavailable(CardNotice.NotSignedIn), state())

    auth.state.value = signedIn
    assertEquals(CardState.Loading, state())
    devices.cache(listOf(device("t-1")), error = ApiError.Offline)
    assertEquals(CardState.Ready(listOf(device("t-1")), fetchedAt, CardNotice.Offline), state())
    // Someone else's error isn't shown; one's own first refresh failing is.
    devices.cache(emptyList(), owner = "someone-else", error = ApiError.Http(500, null))
    assertEquals(CardState.Loading, state())
    devices.devices.value = Cached(emptyList(), "person-1", null, ApiError.Http(500, null))
    assertEquals(CardState.Unavailable(CardNotice.Failed), state())

    auth.state.value = AuthState.SignedOut(AuthState.SignedOut.Reason.SessionExpired)
    devices.cache(listOf(device("t-1")))
    assertEquals(
      CardState.Ready(listOf(device("t-1")), fetchedAt, CardNotice.SessionExpired),
      state(),
    )
  }

  @Test
  fun refreshes_asTheSignedInPerson() = runTest {
    card.refresh(instance, force = false)
    assertEquals(emptyList<String>(), devices.owners)

    auth.state.value = signedIn
    card.refresh(instance, force = false)
    card.refresh(instance, force = true)

    assertEquals(listOf("person-1", "person-1"), devices.owners)
    assertEquals(listOf(DeviceRepository.FRESH_FOR, Duration.ZERO), devices.maxAges)
    assertEquals(listOf(CardTemplate(DEVICES_OVERVIEW)), card.templates().first())
  }

  @Test
  fun content_summarisesSmall_andListsLarger() {
    val actions = mutableListOf<CardAction>()
    var size by mutableStateOf(CardSize.Small)
    val list =
      listOf(device("t-1"), device("t-2", connected = false), device("t-3", enabled = false))
    composeTestRule.setContent { Column { card.Content(list, size) { actions += it } } }

    composeTestRule.onNodeWithText("1 of 3 devices online").assertExists()
    composeTestRule.onNodeWithText("t-1").assertDoesNotExist()

    size = CardSize.Medium
    composeTestRule.onNodeWithText("Offline").assertExists()
    composeTestRule.onNodeWithText("Disabled").assertExists()
    composeTestRule.onNodeWithText("t-2").performClick()
    assertEquals(listOf<CardAction>(CardAction.Open(DeviceDetailKey("d-t-2"))), actions)
  }

  @Test
  fun summary_countsUnreportedDevicesAsNotKnown() {
    val resources = ApplicationProvider.getApplicationContext<Context>().resources
    val reported = listOf(device("t-1"), device("t-2", connected = false))
    val unreported = listOf(device("t-1", connected = null), device("t-2", connected = null))
    val partly = reported + device("t-3", connected = null)
    // A disabled device's connection doesn't matter.
    val disabled = device("t-4", enabled = false, connected = null)

    assertEquals("1 of 2 devices online", reported.summary(resources))
    assertEquals("2 devices, online status not known", unreported.summary(resources))
    assertEquals("1 of 3 devices online, 1 not known", partly.summary(resources))
    assertEquals("1 of 3 devices online", (reported + disabled).summary(resources))
    assertEquals(
      listOf("2 devices, online status not known"),
      card.widgetLines(unreported, CardSize.Small, resources),
    )
  }

  @Test
  fun content_saysWhenConnectionsAreNotKnown() {
    val list = listOf(device("t-1", connected = null))
    composeTestRule.setContent { card.Content(list, CardSize.Medium) {} }

    composeTestRule.onNodeWithText("1 device, online status not known").assertExists()
    composeTestRule.onNodeWithText("Not known").assertExists()
  }

  @Test
  fun content_withoutDevices_saysSo() {
    composeTestRule.setContent { card.Content(emptyList(), CardSize.Large) {} }

    composeTestRule.onNodeWithText("No devices yet.").assertExists()
  }

  @Test
  fun notices_nameHelios() {
    assertEquals(R.string.devices_offline, card.noticeText(CardNotice.Offline))
  }
}
