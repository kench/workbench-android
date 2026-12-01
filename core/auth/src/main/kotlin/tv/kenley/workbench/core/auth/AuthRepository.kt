package tv.kenley.workbench.core.auth

import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

/** Sign-in and sign-out for the UI. */
interface AuthRepository {
  val state: StateFlow<AuthState>

  /** The intent that opens sign-in in a browser tab, or null if it can't start. */
  suspend fun signInIntent(): Intent?

  /** Finishes sign-in with the browser tab's result. */
  suspend fun completeSignIn(result: Intent?)

  /**
   * Signs out here and revokes the session. Returns an intent that also ends the browser session
   * with the identity provider, or null when there's nothing to end. Its result can be ignored.
   */
  suspend fun signOut(): Intent?
}

/** Access tokens for API calls (LLD 2, section 5). */
interface AccessTokenProvider {
  /** A current access token, refreshed if needed. Null when nobody is signed in. */
  suspend fun accessToken(): String?

  /**
   * Called after the API rejects [rejected] (HTTP 401). Refreshes unless another call already did,
   * and returns the new token, or null when nobody is signed in any more.
   */
  suspend fun refreshAfterRejection(rejected: String): String?
}

/**
 * Told when someone signs out, so data that belongs to them can be deleted (LLD 2, section 3.5).
 * Bind implementations into a set with `@IntoSet`. A session that merely expires isn't a sign-out:
 * its cached data stays visible until the next sign-in.
 */
fun interface SignOutListener {
  suspend fun onSignedOut()
}
