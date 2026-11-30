package tv.kenley.workbench.feature.settings

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The Settings tab's root. */
@Serializable data object SettingsKey : NavKey

/** Adds the settings screens to the app's entry provider. */
fun EntryProviderScope<NavKey>.settingsEntries() {
  entry<SettingsKey> { SettingsScreen() }
}
