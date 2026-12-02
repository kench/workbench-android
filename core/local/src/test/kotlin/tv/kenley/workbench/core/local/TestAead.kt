package tv.kenley.workbench.core.local

import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters

/** An AES-256-GCM key in memory, standing in for the Keystore-backed one. */
fun newAead(): Aead {
  AeadConfig.register()
  return KeysetHandle.newBuilder()
    .addEntry(
      KeysetHandle.generateEntryFromParameters(PredefinedAeadParameters.AES256_GCM)
        .withRandomId()
        .makePrimary(),
    )
    .build()
    .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
}

/** Passwords in memory. */
class FakeBoardPasswords(vararg initial: Pair<String, String>) : BoardPasswords {
  val passwords = kotlinx.coroutines.flow.MutableStateFlow(mapOf(*initial))
  override val saved = kotlinx.coroutines.flow.MutableStateFlow(passwords.value.keys)

  override suspend fun password(board: String) = passwords.value[board]

  override suspend fun save(board: String, password: String) {
    passwords.value += board to password
  }

  override suspend fun forget(board: String) {
    passwords.value -= board
  }

  override suspend fun importSeed() = Unit
}
