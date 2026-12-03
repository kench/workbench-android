package tv.kenley.workbench.feature.dashboard

import android.content.Intent
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceDetailRepository
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice

val signedIn = AuthState.SignedIn(Account("person-1", "Kenley"))

fun device(
  name: String,
  enabled: Boolean = true,
  connected: Boolean? = true,
  role: HeliosDevice.Role = HeliosDevice.Role.Scanner,
) =
  HeliosDevice(
    id = "d-$name",
    thingName = name,
    role = role,
    enabled = enabled,
    connected = connected,
    connectionChangedAt = Instant.parse("2026-11-30T12:00:00Z"),
    heliosVersion = "0.12.0",
  )

class FakeAuthRepository(initial: AuthState = signedIn) : AuthRepository {
  override val state = MutableStateFlow(initial)

  override suspend fun signInIntent(): Intent? = null

  override suspend fun completeSignIn(result: Intent?) = Unit

  override suspend fun signOut(): Intent? = null
}

val fetchedAt: Instant = Instant.parse("2026-11-30T12:00:00Z")

val nothingCached = Cached(emptyList<HeliosDevice>(), null, null, null)

/**
 * A cache that a refresh fills with [result], as the real one does. Set [gate] to hold refreshes
 * until it completes.
 */
class FakeDeviceRepository(var result: ApiResult<List<HeliosDevice>>) : DeviceRepository {
  override val devices = MutableStateFlow(nothingCached)
  val owners = mutableListOf<String>()
  val maxAges = mutableListOf<Duration>()
  var gate: CompletableDeferred<Unit>? = null

  override suspend fun refresh(owner: String, ifOlderThan: Duration): ApiResult<Unit> {
    owners += owner
    maxAges += ifOlderThan
    gate?.await()
    val current = devices.value
    devices.value =
      when (val result = result) {
        is ApiResult.Success -> Cached(result.value, owner, fetchedAt, null)
        is ApiResult.Failure ->
          if (current.owner == owner) current.copy(lastError = result.error)
          else Cached(emptyList(), owner, null, result.error)
      }
    return (result as? ApiResult.Failure) ?: ApiResult.Success(Unit)
  }

  fun cache(devices: List<HeliosDevice>, owner: String = "person-1", error: ApiError? = null) {
    this.devices.value = Cached(devices, owner, fetchedAt, error)
  }
}

/** Reports for one device that a refresh fills with [location] and [uplinks]. */
class FakeDeviceDetailRepository(
  var location: ApiResult<DeviceLocation>,
  var uplinks: ApiResult<DeviceUplinks>,
  var streams: ApiResult<DeviceStreams> = ApiResult.Success(DeviceStreams(emptyList())),
) : DeviceDetailRepository {
  val locationCache = MutableStateFlow(Cached<DeviceLocation?>(null, null, null, null))
  val uplinksCache = MutableStateFlow(Cached<DeviceUplinks?>(null, null, null, null))
  val streamsCache = MutableStateFlow(Cached<DeviceStreams?>(null, null, null, null))
  val refreshes = mutableListOf<Triple<String, String, Duration>>()
  var gate: CompletableDeferred<Unit>? = null
  private val refreshedAt = fetchedAt

  override fun location(deviceId: String) = locationCache

  override fun uplinks(deviceId: String) = uplinksCache

  override fun streams(deviceId: String) = streamsCache

  val board = MutableStateFlow<LocalBoard?>(null)

  override fun board(deviceId: String) = board

  override suspend fun refresh(
    owner: String,
    deviceId: String,
    ifOlderThan: Duration,
  ): ApiResult<Unit> {
    refreshes += Triple(owner, deviceId, ifOlderThan)
    gate?.await()
    locationCache.value = locationCache.value.after(location, owner)
    uplinksCache.value = uplinksCache.value.after(uplinks, owner)
    streamsCache.value = streamsCache.value.after(streams, owner)
    return listOf(location, uplinks, streams).filterIsInstance<ApiResult.Failure>().firstOrNull()
      ?: ApiResult.Success(Unit)
  }

  var change: ApiResult<Unit> = ApiResult.Success(Unit)
  val changes = mutableListOf<String>()

  override suspend fun changeStream(
    owner: String,
    deviceId: String,
    streamId: String,
    live: Boolean,
  ): ApiResult<Unit> {
    changes += "${if (live) "start" else "stop"}:$deviceId/$streamId"
    gate?.await()
    return change
  }

  private fun <T> Cached<T?>.after(result: ApiResult<T>, owner: String): Cached<T?> =
    when (result) {
      is ApiResult.Success -> Cached(result.value, owner, refreshedAt, null)
      is ApiResult.Failure ->
        if (this.owner == owner) copy(lastError = result.error)
        else Cached(null, owner, null, result.error)
    }
}
