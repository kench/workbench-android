package tv.kenley.workbench.pebble

import io.rebble.pebblekit2.common.model.PebbleDictionary
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.data.DeviceDetailRepository
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.local.BoardLinks
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.HeliosStream
import tv.kenley.workbench.pebble.WatchProtocol as P

/** The way to the watch app. */
interface WatchSender {
  /** Sends one message; true once the watch has acknowledged it. */
  suspend fun send(message: PebbleDictionary): Boolean

  /** String resource [id] in the phone's language, for a STATUS message. */
  fun text(id: Int): String
}

/** How long a change waits before sending the list again, by when a stream has usually settled. */
private val SETTLE: Duration = Duration.ofSeconds(5)

/** How long to wait for the saved sign-in to load. */
private val SIGN_IN_TIMEOUT: Duration = Duration.ofSeconds(10)

private const val HTTP_FORBIDDEN = 403
private const val HTTP_CONFLICT = 409

/**
 * Answers the watch app (kench/workbench-pebble): its list, start and stop requests. A change goes
 * through the device's board on this network when Workbench is signed in to one, and through the
 * cloud otherwise, exactly as the detail screen's buttons do. The board links stay active while the
 * watch app is open.
 */
@Singleton
class WatchBridge
internal constructor(
  private val auth: AuthRepository,
  private val devices: DeviceRepository,
  private val details: DeviceDetailRepository,
  private val boards: BoardLinks,
  private val sender: WatchSender,
  private val scope: CoroutineScope,
) {
  @Inject
  constructor(
    auth: AuthRepository,
    devices: DeviceRepository,
    details: DeviceDetailRepository,
    boards: BoardLinks,
    sender: WatchSender,
  ) : this(
    auth,
    devices,
    details,
    boards,
    sender,
    CoroutineScope(SupervisorJob() + Dispatchers.Default),
  )

  // One exchange at a time: the watch takes one message at a time.
  private val sending = Mutex()
  private var linking: Job? = null

  /** The watch app opened: look for its streams' boards while it's open. */
  fun opened() {
    if (linking?.isActive == true) return
    linking = scope.launch { boards.linked.collect {} }
  }

  fun closed() {
    linking?.cancel()
    linking = null
  }

  /** Handles a message from the watch app, in the background. */
  fun received(message: PebbleDictionary): Job = scope.launch { handle(message) }

  internal suspend fun handle(message: PebbleDictionary) {
    val command = message[P.COMMAND]?.number()
    val deviceId = (message[P.DEVICE_ID] as? PebbleDictionaryItem.Text)?.value
    val streamId = (message[P.STREAM_ID] as? PebbleDictionaryItem.Text)?.value
    when {
      command == P.COMMAND_LIST -> sendList()
      (command == P.COMMAND_START || command == P.COMMAND_STOP) &&
        deviceId != null &&
        streamId != null -> change(deviceId, streamId, live = command == P.COMMAND_START)
    }
  }

  private suspend fun change(deviceId: String, streamId: String, live: Boolean) {
    val owner = owner() ?: return sendStatus(R.string.watch_sign_in)
    when (val result = details.changeStream(owner, deviceId, streamId, live)) {
      is ApiResult.Success -> {
        sendList()
        delay(SETTLE.toMillis())
        details.refresh(owner, deviceId)
        sendList()
      }
      is ApiResult.Failure -> sendStatus(result.error.changeText())
    }
  }

  /** Every stream of every device, from the cache once anything old is refreshed. */
  private suspend fun sendList() {
    val owner = owner()
    val rows = owner?.let { rows(it) }
    when {
      owner == null -> sendStatus(R.string.watch_sign_in)
      rows == null ->
        sendStatus(devices.devices.first().lastError?.listText() ?: R.string.watch_failed)
      else -> sendRows(rows)
    }
  }

  /** [owner]'s streams, or null if their devices couldn't be fetched. */
  private suspend fun rows(owner: String): List<Row>? {
    devices.refresh(owner, DeviceRepository.FRESH_FOR)
    val cache = devices.devices.first()
    if (cache.owner != owner || cache.fetchedAt == null) return null
    return cache.value
      .flatMap { device ->
        details.refresh(owner, device.id, DeviceRepository.FRESH_FOR)
        val streams = details.streams(device.id).first()
        val mine = streams.value.takeIf { streams.owner == owner }?.streams.orEmpty()
        mine.map { Row(device.id, it.id, "${device.label} · ${it.id}", it) }
      }
      .take(P.MAX_STREAMS)
  }

  /** One message per row, each once the watch took the one before; or COUNT 0 for none. */
  private suspend fun sendRows(rows: List<Row>) {
    sending.withLock {
      if (rows.isEmpty()) sender.send(mapOf(P.COUNT to PebbleDictionaryItem.UInt8(0)))
      for ((index, row) in rows.withIndex()) {
        if (!sender.send(row.message(index, rows.size))) break
      }
    }
  }

  private suspend fun sendStatus(textId: Int) {
    sending.withLock {
      sender.send(mapOf(P.STATUS to PebbleDictionaryItem.Text(sender.text(textId))))
    }
  }

  /** The person signed in, once the saved sign-in has loaded, or null. */
  private suspend fun owner(): String? =
    withTimeoutOrNull(SIGN_IN_TIMEOUT.toMillis()) { auth.state.first { it != AuthState.Loading } }
      .let { (it as? AuthState.SignedIn)?.account?.subject }

  private data class Row(
    val deviceId: String,
    val streamId: String,
    val label: String,
    val stream: HeliosStream,
  ) {
    fun message(index: Int, count: Int): PebbleDictionary =
      mapOf(
        P.INDEX to PebbleDictionaryItem.UInt8(index),
        P.COUNT to PebbleDictionaryItem.UInt8(count),
        P.DEVICE_ID to PebbleDictionaryItem.Text(deviceId),
        P.STREAM_ID to PebbleDictionaryItem.Text(streamId),
        P.LABEL to PebbleDictionaryItem.Text(label),
        P.STATE to PebbleDictionaryItem.UInt8(stream.state.watchState()),
        P.WANTED_LIVE to PebbleDictionaryItem.UInt8(if (stream.wantedLive) 1 else 0),
      )
  }
}

/**
 * An integer from the watch, whatever its width. The Pebble app doesn't keep the width the watch
 * wrote: the Core Devices app hands every unsigned integer over as a UInt32.
 */
internal fun PebbleDictionaryItem.number(): Int? =
  when (this) {
    is PebbleDictionaryItem.UInt8 -> value.toInt()
    is PebbleDictionaryItem.UInt16 -> value.toInt()
    is PebbleDictionaryItem.UInt32 -> value.toInt()
    is PebbleDictionaryItem.Int8 -> value.toInt()
    is PebbleDictionaryItem.Int16 -> value.toInt()
    is PebbleDictionaryItem.Int32 -> value
    else -> null
  }

internal fun HeliosStream.State?.watchState(): Int =
  when (this) {
    HeliosStream.State.Stopped -> P.STATE_STOPPED
    HeliosStream.State.WaitingForInput,
    HeliosStream.State.Starting -> P.STATE_STARTING
    HeliosStream.State.Live -> P.STATE_LIVE
    HeliosStream.State.Reconnecting,
    HeliosStream.State.Failed -> P.STATE_TROUBLE
    HeliosStream.State.Unknown,
    null -> P.STATE_UNKNOWN
  }

/** Why the list couldn't be fetched. */
private fun ApiError.listText(): Int =
  when (this) {
    ApiError.NotSignedIn -> R.string.watch_sign_in
    ApiError.Offline -> R.string.watch_offline
    else -> R.string.watch_failed
  }

/** Why a change didn't go through, as the detail screen says it. */
private fun ApiError.changeText(): Int =
  when {
    this == ApiError.NotSignedIn -> R.string.watch_sign_in
    this == ApiError.Offline -> R.string.watch_offline
    this is ApiError.Http && status == HTTP_FORBIDDEN -> R.string.watch_sign_in_again
    this is ApiError.Http && status == HTTP_CONFLICT -> R.string.watch_refused
    else -> R.string.watch_failed
  }
