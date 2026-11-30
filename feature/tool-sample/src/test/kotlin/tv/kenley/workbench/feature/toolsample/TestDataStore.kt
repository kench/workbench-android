package tv.kenley.workbench.feature.toolsample

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import kotlinx.coroutines.CoroutineScope
import org.junit.rules.TemporaryFolder

/** A Preferences DataStore in [folder], living as long as [scope]. */
fun testDataStore(folder: TemporaryFolder, scope: CoroutineScope): DataStore<Preferences> =
  PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "test.preferences_pb") }
