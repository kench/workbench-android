package tv.kenley.workbench.feature.settings

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState

class FakeAuthRepository(initial: AuthState = AuthState.SignedOut()) : AuthRepository {
  override val state = MutableStateFlow(initial)
  var signInIntent: Intent? = Intent("sign-in")
  var signOutIntent: Intent? = Intent("sign-out")
  val completed = mutableListOf<Intent?>()
  var signOuts = 0

  override suspend fun signInIntent(): Intent? = signInIntent

  override suspend fun completeSignIn(result: Intent?) {
    completed += result
  }

  override suspend fun signOut(): Intent? {
    signOuts++
    return signOutIntent
  }
}
