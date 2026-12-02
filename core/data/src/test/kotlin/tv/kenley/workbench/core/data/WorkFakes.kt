package tv.kenley.workbench.core.data

import android.content.Intent
import java.time.Duration
import kotlinx.coroutines.flow.MutableStateFlow
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.HeliosDevice

val signedIn = AuthState.SignedIn(Account("person-1", "Kenley"))

class FakeAuthRepository(initial: AuthState) : AuthRepository {
  override val state = MutableStateFlow(initial)

  override suspend fun signInIntent(): Intent? = null

  override suspend fun completeSignIn(result: Intent?) = Unit

  override suspend fun signOut(): Intent? = null
}

/** Records refreshes and answers each with [result]. */
class RecordingDeviceRepository(var result: ApiResult<Unit> = ApiResult.Success(Unit)) :
  DeviceRepository {
  override val devices = MutableStateFlow(Cached(emptyList<HeliosDevice>(), null, null, null))
  val refreshes = mutableListOf<Pair<String, Duration>>()

  override suspend fun refresh(owner: String, ifOlderThan: Duration): ApiResult<Unit> {
    refreshes += owner to ifOlderThan
    return result
  }
}
