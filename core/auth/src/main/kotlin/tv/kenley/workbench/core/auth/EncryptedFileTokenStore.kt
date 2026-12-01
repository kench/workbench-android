package tv.kenley.workbench.core.auth

import com.google.crypto.tink.Aead
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private val ASSOCIATED_DATA = "workbench-auth-v1".encodeToByteArray()

/**
 * Saves the session to [file], encrypted with [aead] (AES-256-GCM under an Android Keystore key in
 * the app). The file belongs in `noBackupFilesDir`: a restored copy couldn't be decrypted anyway.
 */
class EncryptedFileTokenStore(
  private val file: File,
  aead: () -> Aead,
  private val ioDispatcher: CoroutineDispatcher,
) : TokenStore {
  private val aead by lazy(aead)

  override suspend fun load(): StoredAuth? =
    withContext(ioDispatcher) {
      if (!file.exists()) return@withContext null
      val json = aead.decrypt(file.readBytes(), ASSOCIATED_DATA).decodeToString()
      Json.decodeFromString(StoredAuth.serializer(), json)
    }

  override suspend fun save(auth: StoredAuth) {
    withContext(ioDispatcher) {
      val json = Json.encodeToString(StoredAuth.serializer(), auth)
      val temporary = File(file.parentFile, "${file.name}.tmp")
      temporary.writeBytes(aead.encrypt(json.encodeToByteArray(), ASSOCIATED_DATA))
      Files.move(
        temporary.toPath(),
        file.toPath(),
        StandardCopyOption.REPLACE_EXISTING,
        StandardCopyOption.ATOMIC_MOVE,
      )
    }
  }

  override suspend fun clear() {
    withContext(ioDispatcher) { file.delete() }
  }
}
