package tv.kenley.workbench.core.auth

import kotlinx.serialization.Serializable

/** Keeps the session across restarts. [EncryptedFileTokenStore] encrypts it (LLD 2, section 4). */
interface TokenStore {
  /** The saved session, or null if there is none. Throws if it can't be read. */
  suspend fun load(): StoredAuth?

  suspend fun save(auth: StoredAuth)

  suspend fun clear()
}

/** What's saved. Access tokens stay in memory only. */
@Serializable
data class StoredAuth(
  val refreshToken: String,
  val idToken: String?,
  val subject: String,
  val displayName: String?,
)
