package tv.kenley.workbench.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceRepository
import tv.kenley.workbench.core.network.HeliosDevice

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** What the Helios devices card shows. */
sealed interface DevicesCardState {
  data object Loading : DevicesCardState

  data object NotSignedIn : DevicesCardState

  data object NotConfigured : DevicesCardState

  /** Loading failed. [offline] tells a network problem from a bad answer. */
  data class Failed(val offline: Boolean) : DevicesCardState

  data class Devices(val devices: List<HeliosDevice>) : DevicesCardState {
    val online: Int
      get() = devices.count { it.enabled && it.connected == true }
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel
@Inject
constructor(auth: AuthRepository, private val repository: DeviceRepository) : ViewModel() {
  private val reloads = MutableStateFlow(0)

  val devices: StateFlow<DevicesCardState> =
    combine(auth.state, reloads) { state, _ -> state }
      .flatMapLatest { state ->
        when (state) {
          is AuthState.SignedIn -> load()
          is AuthState.SignedOut -> flowOf(DevicesCardState.NotSignedIn)
          AuthState.NotConfigured -> flowOf(DevicesCardState.NotConfigured)
          AuthState.Loading -> flowOf(DevicesCardState.Loading)
        }
      }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DevicesCardState.Loading,
      )

  fun reload() {
    reloads.value++
  }

  private fun load(): Flow<DevicesCardState> = flow {
    emit(DevicesCardState.Loading)
    emit(
      when (val result = repository.devices()) {
        is ApiResult.Success -> DevicesCardState.Devices(result.value)
        is ApiResult.Failure ->
          when (result.error) {
            ApiError.NotSignedIn -> DevicesCardState.NotSignedIn
            ApiError.NotConfigured -> DevicesCardState.NotConfigured
            ApiError.Offline -> DevicesCardState.Failed(offline = true)
            ApiError.BadResponse,
            is ApiError.Http -> DevicesCardState.Failed(offline = false)
          }
      },
    )
  }
}
