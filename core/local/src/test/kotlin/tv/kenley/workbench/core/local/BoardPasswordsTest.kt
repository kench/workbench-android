package tv.kenley.workbench.core.local

import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BoardPasswordsTest {
  @get:Rule val folder = TemporaryFolder()
  private val aead = newAead()

  private fun TestScope.store(key: com.google.crypto.tink.Aead = aead) =
    EncryptedBoardPasswords(
      file = File(folder.root, PASSWORD_FILE),
      seed = File(folder.root, SEED_FILE),
      aead = { key },
      ioDispatcher = StandardTestDispatcher(testScheduler),
    )

  private fun seed(json: String) = File(folder.root, SEED_FILE).writeText(json)

  @Test
  fun savesEncrypted_andReadsBackInANewProcess() = runTest {
    store().save("pocket", "s3cretpw")

    assertEquals("s3cretpw", store().password("pocket"))
    val onDisk = File(folder.root, PASSWORD_FILE).readBytes().decodeToString()
    assertFalse(onDisk, "s3cretpw" in onDisk || "pocket" in onDisk)
  }

  @Test
  fun forget() = runTest {
    val store = store()
    store.save("pocket", "a")
    store.save("backpack", "b")

    store.forget("pocket")

    assertNull(store.password("pocket"))
    assertEquals(setOf("backpack"), store().saved.first())
  }

  @Test
  fun aFileThatWontDecrypt_countsAsEmpty() = runTest {
    store().save("pocket", "a")

    assertNull(store(key = newAead()).password("pocket"))
    assertFalse(File(folder.root, PASSWORD_FILE).exists())
  }

  @Test
  fun seededPasswords_areImportedAndTheSeedDeleted() = runTest {
    store().save("pocket", "old")
    seed("""{"pocket":"new","backpack":"b","Not A Name":"x"}""")

    val store = store()
    store.importSeed()

    assertEquals("new", store.password("pocket"))
    assertEquals(setOf("pocket", "backpack"), store.saved.first())
    assertFalse(File(folder.root, SEED_FILE).exists())
    assertEquals("b", store().password("backpack"))
  }

  @Test
  fun aSeedIsAlsoTakenOnFirstUse() = runTest {
    seed("""{"pocket":"p"}""")

    assertEquals("p", store().password("pocket"))
    assertFalse(File(folder.root, SEED_FILE).exists())
  }

  @Test
  fun aMalformedSeed_isDeletedAndIgnored() = runTest {
    for (bad in listOf("not json", """["pocket"]""")) {
      seed(bad)
      val store = store()

      store.importSeed()

      assertEquals(emptySet<String>(), store.saved.first())
      assertFalse(File(folder.root, SEED_FILE).exists())
    }
  }

  @Test
  fun noSeed_importIsANoOp() = runTest {
    store().importSeed()

    assertFalse(File(folder.root, PASSWORD_FILE).exists())
  }
}
