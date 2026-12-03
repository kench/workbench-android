package tv.kenley.workbench.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceDetailRepository
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** How long after a stream change to look again, by when it's usually live or stopped. */
private const val SETTLE_MILLIS = 5_000L

/** Why a stream change didn't go through. */
enum class StreamChangeError {
  /** The session doesn't allow changes: it's from before Workbench asked to, or has ended. */
  SignInAgain,

  /** The device refused the change, and changed nothing. */
  Refused,

  /** Neither the board nor the cloud answered. */
  Offline,
  Failed,
}

/** A stream start or stop: the stream it's for while it's under way, or what went wrong after. */
data class StreamChange(val streamId: String? = null, val error: StreamChangeError? = null)

/**
 * What the device detail screen shows (LLD 3, section 3).
 *
 * @property device the device from the cached list, or null if it isn't there.
 * @property canRefresh whether someone is signed in to refresh.
 * @property change the stream being started or stopped, or why the last change failed.
 * @property board the host of the device's own board when it's on this network and Workbench is
 *   signed in to it, so refreshes read from it, such as `helios-pocket.local`.
 */
data class DeviceDetailState(
  val deviceId: String,
  val device: HeliosDevice? = null,
  val location: CacheView<DeviceLocation> = CacheView(),
  val uplinks: CacheView<DeviceUplinks> = CacheView(),
  val streams: CacheView<DeviceStreams> = CacheView(),
  val refreshing: Boolean = false,
  val canRefresh: Boolean = false,
  val change: StreamChange = StreamChange(),
  val board: String? = null,
)

/** The device's cached reports, before [visibleTo] decides what may be shown. */
private data class Reports(
  val location: Cached<DeviceLocation?>,
  val uplinks: Cached<DeviceUplinks?>,
  val streams: Cached<DeviceStreams?>,
)

@HiltViewModel(assistedFactory = DeviceDetailViewModel.Factory::class)
class DeviceDetailViewModel
@AssistedInject
constructor(
  @Assisted private val deviceId: String,
  private val auth: AuthRepository,
  devices: DeviceRepository,
  private val repository: DeviceDetailRepository,
) : ViewModel() {
  private val refreshing = MutableStateFlow(false)
  private var refreshJob: Job? = null
  private val change = MutableStateFlow(StreamChange())

  // Searched for only while the screen shows. Finding the board reads its reports from it at
  // once, after any refresh already under way.
  private val board =
    repository
      .board(deviceId)
      .map { it?.host }
      .distinctUntilChanged()
      .onEach { host ->
        if (host != null) {
          viewModelScope.launch {
            refreshJob?.join()
            reload()
          }
        }
      }
      .onStart { emit(null) }

  val state: StateFlow<DeviceDetailState> =
    combine(auth.state, devices.devices, reports(), combine(refreshing, change, ::Pair), board) {
        auth,
        devices,
        reports,
        (refreshing, change),
        board ->
        DeviceDetailState(
          deviceId = deviceId,
          device = devices.visibleTo(auth, refreshing).value?.firstOrNull { it.id == deviceId },
          location = reports.location.visibleTo(auth, refreshing),
          uplinks = reports.uplinks.visibleTo(auth, refreshing),
          streams = reports.streams.visibleTo(auth, refreshing),
          refreshing = auth == AuthState.Loading || (auth is AuthState.SignedIn && refreshing),
          canRefresh = auth is AuthState.SignedIn,
          change = change,
          board = board,
        )
      }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DeviceDetailState(deviceId, refreshing = true),
      )

  init {
    // Opening the screen refreshes, unless the reports are only a moment old.
    viewModelScope.launch {
      auth.state
        .map { (it as? AuthState.SignedIn)?.account?.subject }
        .distinctUntilChanged()
        .filterNotNull()
        .collect { refresh(it, DeviceRepository.FRESH_FOR) }
    }
  }

  private fun reports() =
    combine(
      repository.location(deviceId),
      repository.uplinks(deviceId),
      repository.streams(deviceId),
      ::Reports,
    )

  /** Starts [streamId] if [live], or stops it. One change at a time. */
  fun changeStream(streamId: String, live: Boolean) {
    val owner = (auth.state.value as? AuthState.SignedIn)?.account?.subject ?: return
    if (change.value.streamId != null) return
    change.value = StreamChange(streamId)
    viewModelScope.launch {
      val result = repository.changeStream(owner, deviceId, streamId, live)
      change.value = StreamChange(error = (result as? ApiResult.Failure)?.error?.toChangeError())
      if (result is ApiResult.Success) {
        delay(SETTLE_MILLIS)
        refresh(owner, Duration.ZERO)
      }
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
        repository.refresh(owner, deviceId, ifOlderThan)
      } finally {
        refreshing.value = false
      }
    }
  }

  @AssistedFactory
  interface Factory {
    fun create(deviceId: String): DeviceDetailViewModel
  }
}

private const val HTTP_FORBIDDEN = 403
private const val HTTP_CONFLICT = 409

private fun ApiError.toChangeError(): StreamChangeError =
  when {
    this == ApiError.NotSignedIn -> StreamChangeError.SignInAgain
    this == ApiError.Offline -> StreamChangeError.Offline
    // The cloud refuses a token without the write scope.
    this is ApiError.Http && status == HTTP_FORBIDDEN -> StreamChangeError.SignInAgain
    this is ApiError.Http && status == HTTP_CONFLICT -> StreamChangeError.Refused
    else -> StreamChangeError.Failed
  }
