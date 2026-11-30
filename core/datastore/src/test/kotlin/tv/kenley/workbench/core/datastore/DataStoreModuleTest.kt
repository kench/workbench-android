package tv.kenley.workbench.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataStoreModuleTest {
  @Test
  fun dataStore_persistsToTheAppFile() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val key = intPreferencesKey("test.value")

    val dataStore = DataStoreModule.providePreferencesDataStore(context)
    dataStore.edit { it[key] = 3 }

    assertEquals(3, dataStore.data.first()[key])
    assertTrue(File(context.filesDir, "datastore/$PREFERENCES_FILE_NAME.preferences_pb").exists())
  }
}
