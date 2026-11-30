package tv.kenley.workbench.core.auth

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

private const val JWT_PARTS = 3
private val DISPLAY_NAME_CLAIMS = listOf("name", "email", "preferred_username", "cognito:username")

/**
 * Reads the account from an ID token's claims. The token came straight from the token endpoint over
 * TLS, and AppAuth has already checked its issuer, audience, expiry and nonce, so the signature
 * isn't checked again here (OpenID Connect Core 1.0, section 3.1.3.7).
 *
 * @throws IllegalArgumentException if [idToken] isn't a JWT with a `sub` claim.
 */
internal fun accountFromIdToken(idToken: String): Account {
  val parts = idToken.split('.')
  require(parts.size == JWT_PARTS) { "An ID token has three parts" }
  val claims = Json.parseToJsonElement(Base64.getUrlDecoder().decode(parts[1]).decodeToString())
  val subject = claims.jsonObject.string("sub")
  requireNotNull(subject) { "An ID token has a sub claim" }
  val displayName = DISPLAY_NAME_CLAIMS.firstNotNullOfOrNull { claims.jsonObject.string(it) }
  return Account(subject, displayName)
}

private fun JsonObject.string(name: String): String? =
  (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
