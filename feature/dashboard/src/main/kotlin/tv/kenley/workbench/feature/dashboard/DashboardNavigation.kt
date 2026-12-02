package tv.kenley.workbench.feature.dashboard

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The Dashboard tab's root. */
@Serializable data object DashboardKey : NavKey

/** One Helios device's details (LLD 3, section 3). */
@Serializable data class DeviceDetailKey(val deviceId: String) : NavKey

/** Adds the dashboard's screens to the app's entry provider. [navigate] opens a screen. */
fun EntryProviderScope<NavKey>.dashboardEntries(navigate: (NavKey) -> Unit) {
  entry<DashboardKey> { DashboardRoute(onOpenDevice = { navigate(DeviceDetailKey(it)) }) }
  entry<DeviceDetailKey> { DeviceDetailRoute(it) }
}
