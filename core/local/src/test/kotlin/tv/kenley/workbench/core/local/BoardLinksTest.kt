package tv.kenley.workbench.core.local

import java.net.InetAddress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceSource
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice
import tv.kenley.workbench.core.network.StreamControl

@OptIn(ExperimentalCoroutinesApi::class)
class BoardLinksTest {
  private val pocket = board("pocket")
  private val backpack = board("backpack")
  private val spare = board("spare")
  private val search = MutableStateFlow<BoardSearch>(BoardSearch.Found(emptyList()))
  private val sessions = FakeSessions()
  private val streams =
    object : StreamControl {
      override suspend fun start(deviceId: String, streamId: String) = ApiResult.Success(Unit)

      override suspend fun stop(deviceId: String, streamId: String) = ApiResult.Success(Unit)
    }
  private val sources =
    mapOf(
      pocket to BoardSource(ApiResult.Success(listOf(device("d-pocket")))),
      backpack to BoardSource(ApiResult.Failure(ApiError.Offline)),
      spare to BoardSource(ApiResult.Success(listOf(device("d-spare")))),
    )
  private val discovery =
    object : BoardDiscovery {
      override val boards = search
    }

  private fun TestScope.links() =
    HttpBoardLinks(
      discovery,
      sessions,
      { BoardApi(sources.getValue(it), streams) },
      backgroundScope,
    )

  @Test
  fun signedInBoards_areLinkedToTheirDevices() = runTest {
    sessions.access = mapOf(pocket to BoardAccess.SignedIn, backpack to BoardAccess.SignedIn)
    val links = links()
    search.value = BoardSearch.Found(listOf(pocket, backpack, spare))

    // The backpack didn't answer, and there's no password for the spare.
    assertEquals(mapOf("d-pocket" to pocket), links.linked.first { it.isNotEmpty() })
    assertSame(sources.getValue(pocket), links.sourceFor("d-pocket"))
    assertSame(streams, links.streamsFor("d-pocket"))
    assertNull(links.sourceFor("d-spare"))
    assertNull(links.streamsFor("d-spare"))
  }

  @Test
  fun linksGo_whenTheBoardDoesOrNobodyLooks() = runTest {
    sessions.access = mapOf(pocket to BoardAccess.SignedIn)
    search.value = BoardSearch.Found(listOf(pocket))
    val links = links()
    val seen = mutableListOf<Map<String, LocalBoard>>()
    val collecting = backgroundScope.launch { links.linked.collect { seen += it } }
    runCurrent()
    assertEquals(mapOf("d-pocket" to pocket), seen.last())

    search.value = BoardSearch.Failed
    runCurrent()
    assertEquals(emptyMap<String, LocalBoard>(), seen.last())
    assertNull(links.sourceFor("d-pocket"))

    search.value = BoardSearch.Found(listOf(pocket))
    runCurrent()
    assertSame(sources.getValue(pocket), links.sourceFor("d-pocket"))
    collecting.cancel()
    runCurrent()
    assertNull(links.sourceFor("d-pocket"))
  }

  private class FakeSessions : BoardSessions {
    var access = emptyMap<LocalBoard, BoardAccess>()

    override suspend fun signIn(board: LocalBoard, password: String) = BoardAccess.SignedIn

    override suspend fun check(board: LocalBoard) = access[board] ?: BoardAccess.NoPassword

    override suspend fun forget(board: LocalBoard) = Unit
  }

  /** A board's Control API, which knows only which device it is. */
  private class BoardSource(private val devices: ApiResult<List<HeliosDevice>>) : DeviceSource {
    override suspend fun devices() = devices

    override suspend fun location(deviceId: String): ApiResult<DeviceLocation> = unused()

    override suspend fun uplinks(deviceId: String): ApiResult<DeviceUplinks> = unused()

    override suspend fun streams(deviceId: String): ApiResult<DeviceStreams> = unused()

    private fun unused(): Nothing = error("Linking reads only the device")
  }
}

private fun board(name: String) =
  LocalBoard(name, "helios-$name.local", 8080, listOf(InetAddress.getLoopbackAddress()))

private fun device(id: String) =
  HeliosDevice(
    id = id,
    thingName = "t-$id",
    role = HeliosDevice.Role.Transcoder,
    enabled = true,
    connected = true,
    connectionChangedAt = null,
    heliosVersion = "0.19.0",
  )
