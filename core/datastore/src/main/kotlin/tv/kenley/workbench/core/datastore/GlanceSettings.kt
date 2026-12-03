package tv.kenley.workbench.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val SECOND_SCREEN = booleanPreferencesKey("glance.second-screen")

/** Glance screen settings (Workbench LLD 1, section 8.2). */
@Singleton
class GlanceSettings @Inject constructor(private val store: DataStore<Preferences>) {
  /**
   * Whether to show the glance screen on a second built-in screen, such as the Thor's. Off at
   * first.
   */
  val onSecondScreen: Flow<Boolean> = store.data.map { it[SECOND_SCREEN] ?: false }

  suspend fun setOnSecondScreen(on: Boolean) {
    store.edit { it[SECOND_SCREEN] = on }
  }
}
