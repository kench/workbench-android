package tv.kenley.workbench.core.local

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceSource
import tv.kenley.workbench.core.network.StreamControl
import tv.kenley.workbench.core.network.controlApiSource
import tv.kenley.workbench.core.network.controlApiStreams

/** Boards on this network, linked to the Helios devices they are (step 3 of local control). */
interface BoardLinks {
  /**
   * The boards on this network that Workbench is signed in to, by the ID of the device each one is.
   * Searches for boards while collected, and signs in to those with saved passwords.
   */
  val linked: Flow<Map<String, LocalBoard>>

  /** Reads [deviceId]'s reports from its board, while [linked] is collected and has it. */
  fun sourceFor(deviceId: String): DeviceSource?

  /** Starts and stops [deviceId]'s streams on its board, while [linked] is collected and has it. */
  fun streamsFor(deviceId: String): StreamControl?
}

/** What Workbench reaches a board's Control API through. */
internal class BoardApi(val source: DeviceSource, val streams: StreamControl)

/** A board and its Control API. */
private class Link(val board: LocalBoard, val api: BoardApi)

/**
 * Links each board by asking it which device it is: its local Control API lists just that one (`GET
 * /v1/control/devices`), with the same ID the cloud gives it once it has bootstrapped.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
internal class HttpBoardLinks
internal constructor(
  discovery: BoardDiscovery,
  private val sessions: BoardSessions,
  private val apiOf: (LocalBoard) -> BoardApi,
  scope: CoroutineScope,
) : BoardLinks {
  @Inject
  constructor(
    discovery: BoardDiscovery,
    sessions: HttpBoardSessions,
  ) : this(
    discovery,
    sessions,
    { board ->
      BoardApi(
        controlApiSource(board.baseUrl(), sessions.client),
        controlApiStreams(board.baseUrl(), sessions.client),
      )
    },
    CoroutineScope(SupervisorJob() + Dispatchers.Default),
  )

  private val current = MutableStateFlow<Map<String, Link>>(emptyMap())

  // One search however many screens collect it; the links go when the last one stops.
  override val linked: Flow<Map<String, LocalBoard>> =
    discovery.boards
      .mapLatest { search -> if (search is BoardSearch.Found) link(search.boards) else emptyMap() }
      .onEach { current.value = it }
      .onCompletion { current.value = emptyMap() }
      .map { links -> links.mapValues { (_, link) -> link.board } }
      .distinctUntilChanged()
      .shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)

  override fun sourceFor(deviceId: String): DeviceSource? = current.value[deviceId]?.api?.source

  override fun streamsFor(deviceId: String): StreamControl? = current.value[deviceId]?.api?.streams

  private suspend fun link(boards: List<LocalBoard>): Map<String, Link> = coroutineScope {
    boards.map { board -> async { link(board) } }.awaitAll().flatten().toMap()
  }

  private suspend fun link(board: LocalBoard): List<Pair<String, Link>> {
    val api = apiOf(board)
    val devices = if (sessions.check(board) == BoardAccess.SignedIn) api.source.devices() else null
    return (devices as? ApiResult.Success)?.value.orEmpty().map { it.id to Link(board, api) }
  }
}
