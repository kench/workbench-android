package tv.kenley.workbench.feature.toolsample

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The counter's value, kept in the app's Preferences DataStore. */
class CounterRepository @Inject constructor(private val dataStore: DataStore<Preferences>) {
  val count: Flow<Int> = dataStore.data.map { it[COUNT] ?: 0 }

  suspend fun add(delta: Int) {
    dataStore.edit { it[COUNT] = (it[COUNT] ?: 0) + delta }
  }

  suspend fun reset() {
    dataStore.edit { it.remove(COUNT) }
  }

  private companion object {
    val COUNT = intPreferencesKey("tool.sample.counter")
  }
}
