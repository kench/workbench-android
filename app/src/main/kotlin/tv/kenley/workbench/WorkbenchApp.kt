package tv.kenley.workbench

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import tv.kenley.workbench.core.tool.Tool
import tv.kenley.workbench.core.ui.NavigationLayout
import tv.kenley.workbench.core.ui.currentNavigationLayout
import tv.kenley.workbench.feature.dashboard.dashboardEntries
import tv.kenley.workbench.feature.settings.settingsEntries
import tv.kenley.workbench.feature.tools.toolsEntries

/** The app shell: a bottom bar or rail chosen by window size, around the current back stack. */
@Composable
fun WorkbenchApp(tools: Set<Tool>, modifier: Modifier = Modifier) {
  val navigation = rememberWorkbenchNavigationState()
  val layoutType =
    when (currentNavigationLayout()) {
      NavigationLayout.BAR -> NavigationSuiteType.NavigationBar
      NavigationLayout.RAIL -> NavigationSuiteType.NavigationRail
    }

  NavigationSuiteScaffold(
    modifier = modifier,
    layoutType = layoutType,
    navigationSuiteItems = {
      TopLevelDestination.entries.forEach { destination ->
        item(
          selected = destination == navigation.current,
          onClick = { navigation.select(destination) },
          icon = { Icon(painterResource(destination.icon), contentDescription = null) },
          label = { Text(stringResource(destination.label)) },
          modifier = Modifier.testTag(navigationTestTag(destination)),
        )
      }
    },
  ) {
    NavDisplay(
      backStack = navigation.backStack,
      onBack = navigation::back,
      entryDecorators =
        listOf(
          rememberSaveableStateHolderNavEntryDecorator(),
          rememberViewModelStoreNavEntryDecorator(),
        ),
      entryProvider =
        entryProvider<NavKey> {
          dashboardEntries(navigate = navigation::navigate)
          toolsEntries(tools, navigation)
          settingsEntries()
        },
    )
  }
}

/** Test tag of a destination's navigation item. */
fun navigationTestTag(destination: TopLevelDestination): String = "nav-${destination.name}"
