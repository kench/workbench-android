package tv.kenley.workbench.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice
import tv.kenley.workbench.core.network.Uplink

@RunWith(AndroidJUnit4::class)
class DeviceDetailRepositoryTest {
  private val now = Instant.parse("2026-11-30T12:00:00Z")
  private val database =
    Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        WorkbenchDatabase::class.java,
      )
      .allowMainThreadQueries()
      .build()
  private val source = FakeDeviceSource()
  private val clock = TestClock(now)
  private val boards = FakeBoardLinks()
  private val listener = CountingCacheListener()
  private val cloudStreams = FakeStreamControl()
  private val repository =
    CachedDeviceDetailRepository(
      database.heliosDao(),
      source,
      cloudStreams,
      boards,
      clock,
      CacheChanges(setOf(listener)),
    )
  private val uplinks =
    DeviceUplinks(
      listOf(
        Uplink(
          "wlan0",
          "wifi",
          "up",
          true,
          listOf("192.168.5.12/24"),
          "Bench",
          -38,
          emptyList(),
          emptyList(),
        ),
      ),
      now,
    )

  @After
  fun close() {
    database.close()
  }

  @Test
  fun startsEmpty() = runTest {
    assertEquals(Cached(null, null, null, null), repository.location(DEVICE).first())
    assertEquals(Cached(null, null, null, null), repository.uplinks(DEVICE).first())
  }

  @Test
  fun refresh_cachesEveryReport() = runTest {
    source.uplinks = ApiResult.Success(uplinks)

    assertEquals(ApiResult.Success(Unit), repository.refresh(PERSON, DEVICE))

    assertEquals(Cached(sampleLocation(), PERSON, now, null), repository.location(DEVICE).first())
    assertEquals(Cached(uplinks, PERSON, now, null), repository.uplinks(DEVICE).first())
    assertEquals(
      Cached(DeviceStreams(emptyList()), PERSON, now, null),
      repository.streams(DEVICE).first(),
    )
    assertEquals(Cached(null, null, null, null), repository.location("d-other").first())
    assertEquals(1, listener.changes)
  }

  @Test
  fun refresh_readsFromTheDevicesBoard_whileItsLinked() = runTest {
    val board = FakeDeviceSource().apply { location = ApiResult.Success(sampleLocation(9)) }
    boards.sources[DEVICE] = board

    assertEquals(ApiResult.Success(Unit), repository.refresh(PERSON, DEVICE))

    assertEquals(sampleLocation(9), repository.location(DEVICE).first().value)
    assertEquals(
      setOf("location:d-1", "uplinks:d-1", "streams:d-1"),
      board.reportCalls.toSet(),
    )
    assertEquals(emptyList<String>(), source.reportCalls)
  }

  @Test
  fun refresh_boardDoesntAnswer_readsFromTheCloud() = runTest {
    val board = FakeDeviceSource().apply { location = ApiResult.Failure(ApiError.Offline) }
    boards.sources[DEVICE] = board

    assertEquals(ApiResult.Success(Unit), repository.refresh(PERSON, DEVICE))

    assertEquals(sampleLocation(), repository.location(DEVICE).first().value)
    assertEquals(listOf("location:d-1"), source.reportCalls)
  }

  @Test
  fun changeStream_throughTheBoard_refreshesTheStreams() = runTest {
    val board = FakeStreamControl()
    boards.streams[DEVICE] = board

    assertEquals(ApiResult.Success(Unit), repository.changeStream(PERSON, DEVICE, "main", true))

    assertEquals(listOf("start:d-1/main"), board.calls)
    assertEquals(1, listener.changes)
    assertEquals(emptyList<String>(), cloudStreams.calls)
    assertEquals(listOf("streams:d-1"), source.reportCalls)
    assertEquals(now, repository.streams(DEVICE).first().fetchedAt)
  }

  @Test
  fun changeStream_boardDoesntAnswer_goesThroughTheCloud() = runTest {
    boards.streams[DEVICE] = FakeStreamControl(ApiResult.Failure(ApiError.Offline))

    assertEquals(ApiResult.Success(Unit), repository.changeStream(PERSON, DEVICE, "main", false))

    assertEquals(listOf("stop:d-1/main"), cloudStreams.calls)
  }

  @Test
  fun changeStream_refused_isNotRetriedOrRefreshed() = runTest {
    val refused = ApiResult.Failure(ApiError.Http(409, "StreamChangeRefused"))
    boards.streams[DEVICE] = FakeStreamControl(refused)

    assertEquals(refused, repository.changeStream(PERSON, DEVICE, "main", true))

    assertEquals(emptyList<String>(), cloudStreams.calls)
    assertEquals(emptyList<String>(), source.reportCalls)
  }

  @Test
  fun changeStream_withoutABoard_goesThroughTheCloud() = runTest {
    cloudStreams.result = ApiResult.Failure(ApiError.Http(403, null))

    assertEquals(
      ApiResult.Failure(ApiError.Http(403, null)),
      repository.changeStream(PERSON, DEVICE, "main", true),
    )
    assertEquals(listOf("start:d-1/main"), cloudStreams.calls)
  }

  @Test
  fun board_isTheOneLinkedToTheDevice() = runTest {
    val pocket = LocalBoard("pocket", "helios-pocket.local", 8080, emptyList())
    boards.linked.value = mapOf(DEVICE to pocket)

    assertEquals(pocket, repository.board(DEVICE).first())
    assertNull(repository.board("d-other").first())
  }

  @Test
  fun partialFailure_keepsWhatWorkedAndReportsTheError() = runTest {
    repository.refresh(PERSON, DEVICE)
    clock.now = now.plusSeconds(60)
    source.location = ApiResult.Success(sampleLocation(satellites = 9))
    source.uplinks = ApiResult.Failure(ApiError.Offline)

    assertEquals(ApiResult.Failure(ApiError.Offline), repository.refresh(PERSON, DEVICE))

    assertEquals(
      Cached(sampleLocation(satellites = 9), PERSON, clock.now, null),
      repository.location(DEVICE).first(),
    )
    // The earlier uplinks stay, with the error.
    assertEquals(
      Cached(DeviceUplinks(emptyList(), null), PERSON, now, ApiError.Offline),
      repository.uplinks(DEVICE).first(),
    )
  }

  @Test
  fun failure_forSomeoneElse_dropsTheOtherPersonsReport() = runTest {
    repository.refresh(PERSON, DEVICE)
    source.location = ApiResult.Failure(ApiError.Http(404, "DeviceNotFound"))

    repository.refresh("person-2", DEVICE)

    assertEquals(
      Cached(null, "person-2", null, ApiError.Http(404, "DeviceNotFound")),
      repository.location(DEVICE).first(),
    )
  }

  @Test
  fun refresh_ifOlderThan_skipsRecentReports() = runTest {
    repository.refresh(PERSON, DEVICE)
    source.uplinks = ApiResult.Failure(ApiError.Offline)
    repository.refresh(PERSON, DEVICE)
    source.reportCalls.clear()
    clock.now = now.plusSeconds(30)

    repository.refresh(PERSON, DEVICE, Duration.ofMinutes(2))
    repository.refresh("person-2", "d-2", Duration.ofMinutes(2))

    // The location and streams are fresh; the uplinks failed last time; d-2 was never fetched.
    assertEquals(
      listOf("location:d-2", "streams:d-2", "uplinks:$DEVICE", "uplinks:d-2"),
      source.reportCalls.sorted(),
    )
  }

  @Test
  fun unreadableReport_showsAsMissing() = runTest {
    database
      .heliosDao()
      .upsertReport(ReportEntity(DEVICE, "location", PERSON, now.toEpochMilli(), null, "{}"))

    val cached = repository.location(DEVICE).first()

    assertNull(cached.value)
    assertEquals(now, cached.fetchedAt)
  }

  @Test
  fun devicesGoneFromTheList_takeTheirReports() = runTest {
    val devices =
      CachedDeviceRepository(database.heliosDao(), source, clock, CacheChanges(emptySet()))
    repository.refresh(PERSON, DEVICE)
    repository.refresh(PERSON, "d-2")
    source.result = ApiResult.Success(listOf(device("d-2")))

    devices.refresh(PERSON)

    assertNull(repository.location(DEVICE).first().owner)
    assertEquals(PERSON, repository.location("d-2").first().owner)
  }

  @Test
  fun signingOut_clearsTheReports() = runTest {
    repository.refresh(PERSON, DEVICE)

    ClearCacheOnSignOut(database.heliosDao(), CacheChanges(setOf(listener))).onSignedOut()

    assertEquals(Cached(null, null, null, null), repository.uplinks(DEVICE).first())
    assertEquals(2, listener.changes)
  }

  private companion object {
    const val PERSON = "person-1"
    const val DEVICE = "d-1"

    fun device(id: String) =
      HeliosDevice(id, "t-$id", HeliosDevice.Role.Scanner, true, true, null, null)
  }
}
