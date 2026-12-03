package tv.kenley.workbench.core.auth

/** How Workbench signs in to the in-house identity provider (LLD 2, section 2). */
data class IdentityConfig(
  val issuer: String,
  val clientId: String,
  val redirectUri: String,
  val postLogoutRedirectUri: String,
  val scopes: List<String>,
  val resource: String,
) {
  /** False when a build has no client ID. */
  val isConfigured: Boolean
    get() = clientId.isNotBlank()

  companion object {
    private const val HELIOS_CONTROL = "https://helios-control.services.kenley.tv"

    /**
     * The `workbench-android` Cognito app client (identity-provider's `WorkbenchAndroidClientId`
     * output). It's a public client (PKCE, no secret), so its ID isn't a secret.
     */
    val Workbench =
      IdentityConfig(
        // identity-provider's `Issuer` output. The pool uses Cognito's updated issuer format, so
        // tokens carry the `issuer-cognito-idp` host. Discovery under the older `cognito-idp` host
        // reports the older issuer, and AppAuth would reject every ID token as an issuer mismatch.
        issuer = "https://issuer-cognito-idp.us-west-2.amazonaws.com/us-west-2_CldV7cnq6",
        clientId = "go96075nok4b6i8u360agf7kt",
        redirectUri = "tv.kenley.workbench:/oauth2redirect",
        postLogoutRedirectUri = "tv.kenley.workbench:/signedout",
        // write starts and stops streams. A session from before it was asked for lacks it, and the
        // Control API refuses its changes with 403 until the person signs in again.
        scopes = listOf("openid", "$HELIOS_CONTROL/read", "$HELIOS_CONTROL/write"),
        resource = HELIOS_CONTROL,
      )
  }
}
