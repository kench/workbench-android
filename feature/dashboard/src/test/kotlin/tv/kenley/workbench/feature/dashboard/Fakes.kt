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
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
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
