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
  /** False until the app client is deployed and its ID is filled in below. */
  val isConfigured: Boolean
    get() = clientId.isNotBlank()

  companion object {
    private const val HELIOS_CONTROL = "https://helios-control.services.kenley.tv"

    /**
     * The `workbench-android` Cognito app client. It's a public client (PKCE, no secret), so its ID
     * isn't a secret. It stays blank until identity-provider deploys the client.
     */
    val Workbench =
      IdentityConfig(
        issuer = "https://cognito-idp.us-west-2.amazonaws.com/us-west-2_CldV7cnq6",
        clientId = "",
        redirectUri = "tv.kenley.workbench:/oauth2redirect",
        postLogoutRedirectUri = "tv.kenley.workbench:/signedout",
        scopes = listOf("openid", "$HELIOS_CONTROL/read"),
        resource = HELIOS_CONTROL,
      )
  }
}
