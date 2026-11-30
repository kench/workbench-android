package tv.kenley.workbench.feature.dashboard

import android.content.Intent
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceRepository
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

class FakeDeviceRepository(var result: ApiResult<List<HeliosDevice>>) : DeviceRepository {
  var calls = 0

  override suspend fun devices(): ApiResult<List<HeliosDevice>> {
    calls++
    return result
  }
}
