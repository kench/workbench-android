package tv.kenley.workbench.core.auth

/** Whether someone is signed in, as the UI sees it. */
sealed interface AuthState {
  /** Reading the saved session. */
  data object Loading : AuthState

  /** This build has no client ID, so sign-in can't work. */
  data object NotConfigured : AuthState

  /** Nobody is signed in. [reason] says why, so the UI can explain. */
  data class SignedOut(val reason: Reason = Reason.None) : AuthState {
    enum class Reason {
      /** Never signed in, signed out, or cancelled sign-in. */
      None,
      /** Sign-in started but didn't finish, for example because the network failed. */
      SignInFailed,
      /** The saved session ended (refresh token expired or revoked). Sign in again. */
      SessionExpired,
    }
  }

  data class SignedIn(val account: Account) : AuthState
}

/** The signed-in person, from the ID token. */
data class Account(val subject: String, val displayName: String?)
