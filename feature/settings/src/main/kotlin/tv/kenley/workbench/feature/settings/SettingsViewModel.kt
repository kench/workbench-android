package tv.kenley.workbench.feature.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState

/** A browser tab the screen should open for the identity provider. */
sealed interface AuthLaunch {
  val intent: Intent

  /** Sign-in. Pass its result to [SettingsViewModel.onSignInResult]. */
  data class SignIn(override val intent: Intent) : AuthLaunch

  /** Ends the browser session after sign-out. Its result doesn't matter. */
  data class SignOut(override val intent: Intent) : AuthLaunch
}

@HiltViewModel
class SettingsViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
  val authState: StateFlow<AuthState> = auth.state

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
