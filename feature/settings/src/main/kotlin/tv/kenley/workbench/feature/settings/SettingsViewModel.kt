package tv.kenley.workbench.feature.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.local.BoardDiscovery
import tv.kenley.workbench.core.local.BoardSearch

/** A browser tab the screen should open for the identity provider. */
sealed interface AuthLaunch {
  val intent: Intent

  /** Sign-in. Pass its result to [SettingsViewModel.onSignInResult]. */
  data class SignIn(override val intent: Intent) : AuthLaunch

  /** Ends the browser session after sign-out. Its result doesn't matter. */
  data class SignOut(override val intent: Intent) : AuthLaunch
}

private const val STOP_TIMEOUT_MILLIS = 5_000L

@HiltViewModel
class SettingsViewModel
@Inject
constructor(private val auth: AuthRepository, discovery: BoardDiscovery) : ViewModel() {
  val authState: StateFlow<AuthState> = auth.state

  private val searches = MutableStateFlow(0)

  /**
   * Boards on this network, searched for while the screen is open; null before the first result.
   */
  @OptIn(ExperimentalCoroutinesApi::class)
  val boards: StateFlow<BoardSearch?> =
    searches
      .flatMapLatest { discovery.boards }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

  /** Starts the search over, for example after the local network permission is granted. */
  fun searchAgain() {
    searches.value++
  }

  private val pendingLaunches = Channel<AuthLaunch>(Channel.BUFFERED)
  val launches: Flow<AuthLaunch> = pendingLaunches.receiveAsFlow()

  fun signIn() {
    viewModelScope.launch {
      auth.signInIntent()?.let { pendingLaunches.send(AuthLaunch.SignIn(it)) }
    }
  }

  fun onSignInResult(result: Intent?) {
    viewModelScope.launch { auth.completeSignIn(result) }
  }

  fun signOut() {
    viewModelScope.launch { auth.signOut()?.let { pendingLaunches.send(AuthLaunch.SignOut(it)) } }
  }
}
