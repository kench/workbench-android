package tv.kenley.workbench.core.auth

import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import java.io.File
import java.security.GeneralSecurityException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EncryptedFileTokenStoreTest {
  @get:Rule val folder = TemporaryFolder()

  private val auth = StoredAuth("refresh-1", "id-1", "person-1", "Kenley")

  @Test
  fun savesLoadsAndClears() = runTest {
    val file = File(folder.root, "auth.bin")
    val store = EncryptedFileTokenStore(file, { newAead() }, StandardTestDispatcher(testScheduler))

    assertNull(store.load())
    store.save(auth)
    assertEquals(auth, store.load())
    assertFalse(file.readBytes().decodeToString().contains("refresh-1"))
    store.save(auth.copy(refreshToken = "refresh-2"))
    assertEquals("refresh-2", store.load()?.refreshToken)
    store.clear()
    assertNull(store.load())
  }

  @Test(expected = GeneralSecurityException::class)
  fun load_withAnotherKey_throws() = runTest {
    val file = File(folder.root, "auth.bin")
    val dispatcher = StandardTestDispatcher(testScheduler)
    EncryptedFileTokenStore(file, { newAead() }, dispatcher).save(auth)

    EncryptedFileTokenStore(file, { newAead() }, dispatcher).load()
  }

  private fun newAead(): Aead {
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
}
