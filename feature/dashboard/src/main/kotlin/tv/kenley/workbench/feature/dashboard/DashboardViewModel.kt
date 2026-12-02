package tv.kenley.workbench.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.HeliosDevice

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * What the Helios devices card shows: the cached devices, if any, plus a notice when something
 * needs attention, so an error never hides the last known list (HLD 7.3).
 *
 * @property devices the devices to list, or null when there's nothing to show yet.
 * @property updatedAt when [devices] were fetched.
 * @property refreshing whether a refresh is running.
 */
data class DevicesCardState(
  val devices: List<HeliosDevice>? = null,
  val updatedAt: Instant? = null,
  val refreshing: Boolean = false,
  val notice: Notice? = null,
) {
  enum class Notice {
    NotSignedIn,
    SessionExpired,
    NotConfigured,
    /** The last refresh couldn't reach Helios. */
    Offline,
    /** The last refresh got an error or an answer that didn't match the contract. */
    Failed,
  }

  val online: Int
    get() = devices.orEmpty().count { it.enabled && it.connected == true }
}

@HiltViewModel
class DashboardViewModel
@Inject
constructor(private val auth: AuthRepository, private val repository: DeviceRepository) :
  ViewModel() {
  private val refreshing = MutableStateFlow(false)
  private var refreshJob: Job? = null

  val devices: StateFlow<DevicesCardState> =
    combine(auth.state, repository.devices, refreshing, ::cardState)
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DevicesCardState(refreshing = true),
      )

  init {
    // The cache shows at once; refresh it whenever someone signs in or the screen opens, unless the
    // background refresh just did.
    viewModelScope.launch {
      auth.state
        .map { (it as? AuthState.SignedIn)?.account?.subject }
        .distinctUntilChanged()
        .filterNotNull()
        .collect { refresh(it, DeviceRepository.FRESH_FOR) }
    }
  }

  fun reload() {
    (auth.state.value as? AuthState.SignedIn)?.let { refresh(it.account.subject, Duration.ZERO) }
  }

  private fun refresh(owner: String, ifOlderThan: Duration) {
    if (refreshJob?.isActive == true) return
    refreshJob = viewModelScope.launch {
      refreshing.value = true
      try {
        repository.refresh(owner, ifOlderThan)
      } finally {
        refreshing.value = false
      }
    }
  }
}

private fun cardState(
  auth: AuthState,
  cache: Cached<List<HeliosDevice>>,
  refreshing: Boolean,
): DevicesCardState {
  val view = cache.visibleTo(auth, refreshing)
  return DevicesCardState(
    devices = view.value,
    updatedAt = view.updatedAt,
    refreshing = auth == AuthState.Loading || (auth is AuthState.SignedIn && refreshing),
    notice = view.notice,
  )
}
