package tv.kenley.workbench.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceSource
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
  private val repository =
    CachedDeviceRepository(database.heliosDao(), source, Clock.fixed(now, ZoneOffset.UTC))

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

    ClearCacheOnSignOut(database.heliosDao()).onSignedOut()

    assertEquals(Cached(emptyList<HeliosDevice>(), null, null, null), repository.devices.first())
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

private class FakeDeviceSource : DeviceSource {
  var result: ApiResult<List<HeliosDevice>> = ApiResult.Success(emptyList())

  override suspend fun devices(): ApiResult<List<HeliosDevice>> = result
}
