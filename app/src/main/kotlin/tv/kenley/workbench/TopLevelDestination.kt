package tv.kenley.workbench

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import tv.kenley.workbench.feature.dashboard.DashboardKey
import tv.kenley.workbench.feature.settings.SettingsKey
import tv.kenley.workbench.feature.tools.ToolsKey

/** The tabs in the navigation bar or rail, in order. Each keeps its own back stack. */
enum class TopLevelDestination(
  val rootKey: NavKey,
  @param:StringRes val label: Int,
  @param:DrawableRes val icon: Int,
) {
  DASHBOARD(DashboardKey, R.string.nav_dashboard, R.drawable.ic_nav_dashboard),
  TOOLS(ToolsKey, R.string.nav_tools, R.drawable.ic_nav_tools),
  SETTINGS(SettingsKey, R.string.nav_settings, R.drawable.ic_nav_settings),
}
