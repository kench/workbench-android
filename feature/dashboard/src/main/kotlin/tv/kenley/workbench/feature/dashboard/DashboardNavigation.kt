package tv.kenley.workbench.feature.dashboard

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The Dashboard tab's root. */
@Serializable data object DashboardKey : NavKey

/** Adds the dashboard's screens to the app's entry provider. */
fun EntryProviderScope<NavKey>.dashboardEntries() {
  entry<DashboardKey> { DashboardScreen() }
}
