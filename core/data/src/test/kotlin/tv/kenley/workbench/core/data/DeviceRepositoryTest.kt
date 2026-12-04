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
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.HeliosDevice

@RunWith(AndroidJUnit4::class)
class DeviceRepositoryTest {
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
  private val listener = CountingCacheListener()
  private val repository =
    CachedDeviceRepository(database.heliosDao(), source, clock, CacheChanges(setOf(listener)))

  @After
  fun close() {
    database.close()
  }

  @Test
  fun startsEmpty() = runTest {
    assertEquals(Cached(emptyList<HeliosDevice>(), null, null, null), repository.devices.first())
  }

  @Test
  fun refresh_cachesTheDevicesByName() = runTest {
    source.result = ApiResult.Success(listOf(device("t-b"), device("t-a", role = null)))

    assertEquals(ApiResult.Success(Unit), repository.refresh(PERSON))

    assertEquals(
      Cached(listOf(device("t-a", role = null), device("t-b")), PERSON, now, null),
      repository.devices.first(),
    )
    assertEquals(1, listener.changes)
  }

  @Test
  fun refresh_keepsNamesAndOrdersByThem() = runTest {
    val orange = device("t-a").copy(name = "Orange Pi")
    val scanner = device("t-z").copy(name = "check-in scanner")
    source.result = ApiResult.Success(listOf(orange, device("t-m"), scanner))

    assertEquals(ApiResult.Success(Unit), repository.refresh(PERSON))

    assertEquals(listOf(scanner, orange, device("t-m")), repository.devices.first().value)
  }

  @Test
  fun refresh_dropsDevicesTheApiNoLongerLists() = runTest {
    source.result = ApiResult.Success(listOf(device("t-a"), device("t-b")))
    repository.refresh(PERSON)
    source.result = ApiResult.Success(listOf(device("t-b")))

    repository.refresh(PERSON)

    assertEquals(listOf(device("t-b")), repository.devices.first().value)
  }

  @Test
  fun failedRefresh_keepsTheCacheAndRecordsTheError() = runTest {
    source.result = ApiResult.Success(listOf(device("t-a")))
    repository.refresh(PERSON)
    source.result = ApiResult.Failure(ApiError.Offline)

    assertEquals(ApiResult.Failure(ApiError.Offline), repository.refresh(PERSON))

    assertEquals(
      Cached(listOf(device("t-a")), PERSON, now, ApiError.Offline),
      repository.devices.first(),
    )
    source.result = ApiResult.Success(listOf(device("t-a")))
    repository.refresh(PERSON)
    assertEquals(null, repository.devices.first().lastError)
  }

  @Test
  fun failedRefresh_forSomeoneElse_dropsTheOtherPersonsDevices() = runTest {
    source.result = ApiResult.Success(listOf(device("t-a")))
    repository.refresh(PERSON)
    source.result = ApiResult.Failure(ApiError.Http(500, null))

    repository.refresh("person-2")

    assertEquals(
      Cached(emptyList<HeliosDevice>(), "person-2", null, ApiError.Http(500, null)),
      repository.devices.first(),
    )
  }

  @Test
  fun signingOut_clearsTheCache() = runTest {
    source.result = ApiResult.Success(listOf(device("t-a")))
    repository.refresh(PERSON)

    ClearCacheOnSignOut(database.heliosDao(), CacheChanges(setOf(listener))).onSignedOut()

    assertEquals(Cached(emptyList<HeliosDevice>(), null, null, null), repository.devices.first())
  }

  @Test
  fun refresh_ifOlderThan_skipsARecentCache() = runTest {
    source.result = ApiResult.Success(listOf(device("t-a")))
    repository.refresh(PERSON)
    clock.now = now.plus(Duration.ofSeconds(119))

    assertEquals(ApiResult.Success(Unit), repository.refresh(PERSON, Duration.ofMinutes(2)))

    assertEquals(1, source.calls)
    assertEquals(now, repository.devices.first().fetchedAt)
  }

  @Test
  fun refresh_ifOlderThan_fetchesAnOldCache() = runTest {
    source.result = ApiResult.Success(listOf(device("t-a")))
    repository.refresh(PERSON)
    clock.now = now.plus(Duration.ofMinutes(2))

    repository.refresh(PERSON, Duration.ofMinutes(2))

    assertEquals(2, source.calls)
    assertEquals(clock.now, repository.devices.first().fetchedAt)
  }

  @Test
  fun refresh_ifOlderThan_fetchesAfterAnErrorOrForSomeoneElse() = runTest {
    val fresh = Duration.ofHours(1)
    repository.refresh(PERSON, fresh) // Nothing cached yet.
    repository.refresh("person-2", fresh) // PERSON's cache.
    source.result = ApiResult.Failure(ApiError.Offline)
    repository.refresh("person-2")

    repository.refresh("person-2", fresh) // The last refresh failed.

    assertEquals(4, source.calls)
  }

  private companion object {
    const val PERSON = "person-1"

    fun device(name: String, role: HeliosDevice.Role? = HeliosDevice.Role.Scanner) =
      HeliosDevice(
        id = "d-$name",
        thingName = name,
        role = role ?: HeliosDevice.Role.Unknown,
        enabled = role != null,
        connected = if (role == null) null else true,
        connectionChangedAt = if (role == null) null else Instant.parse("2026-11-30T11:00:00Z"),
        heliosVersion = if (role == null) null else "0.12.0",
      )
  }
}
