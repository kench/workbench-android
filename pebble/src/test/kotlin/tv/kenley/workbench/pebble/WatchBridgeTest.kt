package tv.kenley.workbench.pebble

import android.content.Intent
import io.rebble.pebblekit2.common.model.PebbleDictionary
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceDetailRepository
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.local.BoardLinks
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceSource
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice
import tv.kenley.workbench.core.network.HeliosStream
import tv.kenley.workbench.core.network.StreamControl
import tv.kenley.workbench.pebble.WatchProtocol as P

@OptIn(ExperimentalCoroutinesApi::class)
class WatchBridgeTest {
  private val auth = FakeAuth()
  private val devices = FakeDevices()
  private val details = FakeDetails()
  private val boards = FakeBoardLinks()
  private val sent = mutableListOf<PebbleDictionary>()
  private var delivered = true

  private fun TestScope.bridge() =
    WatchBridge(
      auth,
      devices,
      details,
      boards,
      object : WatchSender {
        override suspend fun send(message: PebbleDictionary): Boolean {
          sent += message
          return delivered
        }

        override fun text(id: Int) = "text-$id"
      },
      backgroundScope,
    )

  private fun command(command: Int, device: String? = null, stream: String? = null) =
    buildMap<UInt, PebbleDictionaryItem> {
      // As the Core Devices Pebble app delivers it: every unsigned integer as a UInt32.
      put(P.COMMAND, PebbleDictionaryItem.UInt32(command.toUInt()))
      device?.let { put(P.DEVICE_ID, PebbleDictionaryItem.Text(it)) }
      stream?.let { put(P.STREAM_ID, PebbleDictionaryItem.Text(it)) }
    }

  private fun status(id: Int) = mapOf(P.STATUS to PebbleDictionaryItem.Text("text-$id"))

  private fun PebbleDictionary.text(key: UInt) = (this[key] as PebbleDictionaryItem.Text).value

  private fun PebbleDictionary.number(key: UInt) =
    (this[key] as PebbleDictionaryItem.UInt8).value.toInt()

  @Test
  fun number_readsEveryIntegerWidth() {
    assertEquals(1, PebbleDictionaryItem.UInt8(1).number())
    assertEquals(2, PebbleDictionaryItem.UInt16(2.toUShort()).number())
    assertEquals(3, PebbleDictionaryItem.UInt32(3u).number())
    assertEquals(-1, PebbleDictionaryItem.Int8((-1).toByte()).number())
    assertEquals(-2, PebbleDictionaryItem.Int16((-2).toShort()).number())
    assertEquals(-3, PebbleDictionaryItem.Int32(-3).number())
    assertEquals(null, PebbleDictionaryItem.Text("1").number())
  }

  @Test
  fun list_sendsEveryStreamOfEveryDevice() = runTest {
    auth.state.value = SIGNED_IN
    devices.cache(device("pocket"), device("backpack"))
    details.streams["d-pocket"] =
      streams(stream("main", HeliosStream.State.Live, true), stream("backup", null, false))
    details.streams["d-backpack"] = streams(stream("main", HeliosStream.State.Reconnecting, true))

    bridge().handle(command(P.COMMAND_LIST))

    assertEquals(3, sent.size)
    val first = sent[0]
    assertEquals(0, first.number(P.INDEX))
    assertEquals(3, first.number(P.COUNT))
    assertEquals("d-pocket", first.text(P.DEVICE_ID))
    assertEquals("main", first.text(P.STREAM_ID))
    assertEquals("pocket · main", first.text(P.LABEL))
    assertEquals(P.STATE_LIVE, first.number(P.STATE))
    assertEquals(1, first.number(P.WANTED_LIVE))
    assertEquals(P.STATE_UNKNOWN, sent[1].number(P.STATE))
    assertEquals(0, sent[1].number(P.WANTED_LIVE))
    assertEquals("backpack · main", sent[2].text(P.LABEL))
    assertEquals(P.STATE_TROUBLE, sent[2].number(P.STATE))
    // Anything old is refreshed first.
    assertEquals(listOf(DeviceRepository.FRESH_FOR), devices.maxAges)
    assertEquals(listOf("d-pocket", "d-backpack"), details.refreshes.map { it.first })
  }

  @Test
  fun list_keepsToSixteen_andStopsWhenTheWatchDoesntTakeOne() = runTest {
    auth.state.value = SIGNED_IN
    devices.cache(device("pocket"))
    details.streams["d-pocket"] =
      streams(*Array(20) { stream("s$it", HeliosStream.State.Stopped, false) })

    bridge().handle(command(P.COMMAND_LIST))
    assertEquals(16, sent.size)
    assertEquals(16, sent.last().number(P.COUNT))

    sent.clear()
    delivered = false
    bridge().handle(command(P.COMMAND_LIST))
    assertEquals(1, sent.size)
  }

  @Test
  fun list_withNoStreams_saysSo() = runTest {
    auth.state.value = SIGNED_IN
    devices.cache(device("pocket"))

    bridge().handle(command(P.COMMAND_LIST))

    assertEquals(listOf(mapOf(P.COUNT to PebbleDictionaryItem.UInt8(0))), sent)
  }

  @Test
  fun list_saysWhyThereIsNone() = runTest {
    val bridge = bridge()
    auth.state.value = AuthState.SignedOut()
    bridge.handle(command(P.COMMAND_LIST))
    assertEquals(status(R.string.watch_sign_in), sent.last())

    auth.state.value = SIGNED_IN
    for ((error, text) in
      listOf(
        ApiError.Offline to R.string.watch_offline,
        ApiError.NotSignedIn to R.string.watch_sign_in,
        ApiError.Http(500, null) to R.string.watch_failed,
        null to R.string.watch_failed,
      )) {
      devices.devices.value = Cached(emptyList(), PERSON, null, error)
      bridge.handle(command(P.COMMAND_LIST))
      assertEquals(status(text), sent.last())
    }
  }

  @Test
  fun list_ofSomeoneElse_isntSent() = runTest {
    auth.state.value = SIGNED_IN
    devices.cache(device("pocket"))
    details.streams["d-pocket"] = streams(stream("main", HeliosStream.State.Live, true))
    details.streamsOwner = "someone-else"

    bridge().handle(command(P.COMMAND_LIST))

    assertEquals(listOf(mapOf(P.COUNT to PebbleDictionaryItem.UInt8(0))), sent)
  }

  @Test
  fun start_changesTheStream_thenSendsTheListNowAndOnceSettled() = runTest {
    auth.state.value = SIGNED_IN
    devices.cache(device("pocket"))
    details.streams["d-pocket"] = streams(stream("main", HeliosStream.State.Stopped, false))
    val bridge = bridge()

    bridge.received(command(P.COMMAND_START, "d-pocket", "main"))
    runCurrent()
    assertEquals(listOf("start:d-pocket/main"), details.changes)
    assertEquals(1, sent.size)

    advanceTimeBy(Duration.ofSeconds(6).toMillis())
    runCurrent()
    assertEquals(2, sent.size)
    // Once settled, the stream is fetched again whatever its age.
    assertTrue(Triple("d-pocket", PERSON, Duration.ZERO) in details.refreshes)
  }

  @Test
  fun stop_failure_saysWhy() = runTest {
    auth.state.value = SIGNED_IN
    val bridge = bridge()
    for ((error, text) in
      listOf(
        ApiError.Http(403, null) to R.string.watch_sign_in_again,
        ApiError.Http(409, "StreamChangeRefused") to R.string.watch_refused,
        ApiError.Offline to R.string.watch_offline,
        ApiError.NotSignedIn to R.string.watch_sign_in,
        ApiError.BadResponse to R.string.watch_failed,
      )) {
      details.change = ApiResult.Failure(error)
      bridge.handle(command(P.COMMAND_STOP, "d-pocket", "main"))
      assertEquals(status(text), sent.last())
    }
    assertEquals("stop:d-pocket/main", details.changes.last())
  }

  @Test
  fun change_signedOut_orIncomplete_changesNothing() = runTest {
    val bridge = bridge()
    auth.state.value = AuthState.SignedOut()
    bridge.handle(command(P.COMMAND_START, "d-pocket", "main"))
    assertEquals(status(R.string.watch_sign_in), sent.single())

    auth.state.value = SIGNED_IN
    bridge.handle(command(P.COMMAND_START, "d-pocket"))
    bridge.handle(command(99))
    bridge.handle(emptyMap())
    assertEquals(emptyList<String>(), details.changes)
    assertEquals(1, sent.size)
  }

  @Test
  fun openWatchApp_keepsTheBoardLinksActive() = runTest {
    val bridge = bridge()

    bridge.opened()
    bridge.opened()
    runCurrent()
    assertEquals(1, boards.watching)

    bridge.closed()
    runCurrent()
    assertEquals(0, boards.watching)
    bridge.closed()
  }

  @Test
  fun streamStates_mapToTheWatchs() {
    assertEquals(P.STATE_STOPPED, HeliosStream.State.Stopped.watchState())
    assertEquals(P.STATE_STARTING, HeliosStream.State.WaitingForInput.watchState())
    assertEquals(P.STATE_STARTING, HeliosStream.State.Starting.watchState())
    assertEquals(P.STATE_LIVE, HeliosStream.State.Live.watchState())
    assertEquals(P.STATE_TROUBLE, HeliosStream.State.Failed.watchState())
    assertEquals(P.STATE_UNKNOWN, HeliosStream.State.Unknown.watchState())
  }

  @Test
  fun signIn_waitsForTheSavedSession() = runTest {
    val bridge = bridge()
    devices.cache(device("pocket"))

    val handling = bridge.received(command(P.COMMAND_LIST))
    runCurrent()
    assertFalse(handling.isCompleted)
    auth.state.value = SIGNED_IN
    runCurrent()
    assertTrue(handling.isCompleted)
    assertEquals(listOf(mapOf(P.COUNT to PebbleDictionaryItem.UInt8(0))), sent)
  }
}

private const val PERSON = "person-1"
private val SIGNED_IN = AuthState.SignedIn(Account(PERSON, "Kenley"))
private val FETCHED: Instant = Instant.parse("2026-12-03T05:00:00Z")

private fun device(name: String) =
  HeliosDevice(
    id = "d-$name",
    thingName = name,
    role = HeliosDevice.Role.Transcoder,
    enabled = true,
    connected = true,
    connectionChangedAt = null,
    heliosVersion = null,
  )

private fun stream(id: String, state: HeliosStream.State?, wantedLive: Boolean) =
  HeliosStream(
    id = id,
    wantedLive = wantedLive,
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

private fun streams(vararg streams: HeliosStream) = DeviceStreams(streams.toList())

private class FakeAuth : AuthRepository {
  override val state = MutableStateFlow<AuthState>(AuthState.Loading)

  override suspend fun signInIntent(): Intent? = null

  override suspend fun completeSignIn(result: Intent?) = Unit

  override suspend fun signOut(): Intent? = null
}

private class FakeDevices : DeviceRepository {
  override val devices = MutableStateFlow(Cached(emptyList<HeliosDevice>(), null, null, null))
  val maxAges = mutableListOf<Duration>()

  fun cache(vararg list: HeliosDevice) {
    devices.value = Cached(list.toList(), PERSON, FETCHED, null)
  }

  override suspend fun refresh(owner: String, ifOlderThan: Duration): ApiResult<Unit> {
    maxAges += ifOlderThan
    return ApiResult.Success(Unit)
  }
}

private class FakeDetails : DeviceDetailRepository {
  val streams = mutableMapOf<String, DeviceStreams>()
  var streamsOwner = PERSON
  val refreshes = mutableListOf<Triple<String, String, Duration>>()
  val changes = mutableListOf<String>()
  var change: ApiResult<Unit> = ApiResult.Success(Unit)

  override fun location(deviceId: String): Flow<Cached<DeviceLocation?>> = emptyFlow()

  override fun uplinks(deviceId: String): Flow<Cached<DeviceUplinks?>> = emptyFlow()

  override fun streams(deviceId: String): Flow<Cached<DeviceStreams?>> =
    MutableStateFlow(Cached(streams[deviceId], streamsOwner, FETCHED, null))

  override fun board(deviceId: String): Flow<LocalBoard?> = emptyFlow()

  override suspend fun refresh(
    owner: String,
    deviceId: String,
    ifOlderThan: Duration,
  ): ApiResult<Unit> {
    refreshes += Triple(deviceId, owner, ifOlderThan)
    return ApiResult.Success(Unit)
  }

  override suspend fun changeStream(
    owner: String,
    deviceId: String,
    streamId: String,
    live: Boolean,
  ): ApiResult<Unit> {
    changes += "${if (live) "start" else "stop"}:$deviceId/$streamId"
    return change
  }
}

private class FakeBoardLinks : BoardLinks {
  var watching = 0

  override val linked: Flow<Map<String, LocalBoard>> = flow {
    watching++
    try {
      kotlinx.coroutines.awaitCancellation()
    } finally {
      watching--
    }
  }

  override fun sourceFor(deviceId: String): DeviceSource? = null

  override fun streamsFor(deviceId: String): StreamControl? = null
}
