package tv.kenley.workbench.core.local

import com.google.crypto.tink.Aead
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.GeneralSecurityException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Each board's console password, by board name, kept encrypted on this device (owner's choice). */
interface BoardPasswords {
  /** The names of boards with a saved password. */
  val saved: Flow<Set<String>>

  suspend fun password(board: String): String?

  suspend fun save(board: String, password: String)

  suspend fun forget(board: String)

  /** Takes in passwords seeded over ADB (`scripts/seed-board-passwords.sh`), if any are waiting. */
  suspend fun importSeed()
}

/** The file `scripts/seed-board-passwords.sh` writes, in `noBackupFilesDir`. */
internal const val SEED_FILE = "board-passwords-import.json"

private val ASSOCIATED_DATA = "workbench-board-passwords-v1".encodeToByteArray()
private val BOARD_NAME = Regex("[a-z0-9]([a-z0-9-]{0,54}[a-z0-9])?")
private val PASSWORDS = MapSerializer(String.serializer(), String.serializer())

/**
 * [BoardPasswords] in [file], as JSON encrypted with [aead] (the app's Keystore-backed key). A file
 * that can't be decrypted, for example after the key was lost, counts as empty.
 */
internal class EncryptedBoardPasswords(
  private val file: File,
  private val seed: File,
  aead: () -> Aead,
  private val ioDispatcher: CoroutineDispatcher,
) : BoardPasswords {
  private val aead by lazy(aead)
  private val mutex = Mutex()
  private val passwords = MutableStateFlow<Map<String, String>?>(null)

  override val saved: Flow<Set<String>> =
    passwords.onStart { loaded() }.filterNotNull().map { it.keys }

  override suspend fun password(board: String): String? = loaded()[board]

  override suspend fun save(board: String, password: String) = update { it + (board to password) }

  override suspend fun forget(board: String) = update { it - board }

  override suspend fun importSeed() {
    if (!withContext(ioDispatcher) { seed.exists() }) return
    loaded()
    mutex.withLock { importLocked() }
  }

  private suspend fun loaded(): Map<String, String> = mutex.withLock {
    passwords.value
      ?: withContext(ioDispatcher) { read() }.also { passwords.value = it }.let { importLocked() }
  }

  /** Call with [mutex] held, after loading. Deletes the seed whatever it holds. */
  private suspend fun importLocked(): Map<String, String> {
    val current = checkNotNull(passwords.value)
    val seeded =
      withContext(ioDispatcher) {
        if (!seed.exists()) return@withContext emptyMap()
        try {
          Json.decodeFromString(PASSWORDS, seed.readText()).filterKeys { BOARD_NAME.matches(it) }
        } catch (expected: SerializationException) {
          emptyMap()
        } catch (expected: IllegalArgumentException) {
          emptyMap()
        } finally {
          seed.delete()
        }
      }
    if (seeded.isEmpty()) return current
    return (current + seeded).also { write(it) }
  }

  private suspend fun update(change: (Map<String, String>) -> Map<String, String>) {
    loaded()
    mutex.withLock { write(change(checkNotNull(passwords.value))) }
  }

  private fun read(): Map<String, String> {
    if (!file.exists()) return emptyMap()
    return try {
      Json.decodeFromString(
        PASSWORDS,
        aead.decrypt(file.readBytes(), ASSOCIATED_DATA).decodeToString(),
      )
    } catch (expected: GeneralSecurityException) {
      file.delete()
      emptyMap()
    }
  }

  private suspend fun write(passwords: Map<String, String>) {
    withContext(ioDispatcher) {
      val json = Json.encodeToString(PASSWORDS, passwords)
      val temporary = File(file.parentFile, "${file.name}.tmp")
      temporary.writeBytes(aead.encrypt(json.encodeToByteArray(), ASSOCIATED_DATA))
      Files.move(
        temporary.toPath(),
        file.toPath(),
        StandardCopyOption.REPLACE_EXISTING,
        StandardCopyOption.ATOMIC_MOVE,
      )
    }
    this.passwords.value = passwords
  }
}
