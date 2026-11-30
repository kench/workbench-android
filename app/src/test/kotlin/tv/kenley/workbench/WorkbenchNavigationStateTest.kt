package tv.kenley.workbench

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test
import tv.kenley.workbench.feature.dashboard.DashboardKey
import tv.kenley.workbench.feature.settings.SettingsKey
import tv.kenley.workbench.feature.tools.ToolsKey

class WorkbenchNavigationStateTest {
  private val state =
    WorkbenchNavigationState(
      stacks = TopLevelDestination.entries.associateWith { mutableStateListOf(it.rootKey) },
      selected = mutableStateOf(TopLevelDestination.DASHBOARD),
    )

  @Test
  fun startsOnTheDashboard() {
    assertEquals(TopLevelDestination.DASHBOARD, state.current)
    assertEquals(listOf<NavKey>(DashboardKey), state.backStack)
  }

  @Test
  fun otherTabs_stackOnTopOfTheDashboard() {
    state.select(TopLevelDestination.TOOLS)
    state.navigate(DetailKey)

    assertEquals(listOf(DashboardKey, ToolsKey, DetailKey), state.backStack)
  }

  @Test
  fun switchingTabs_keepsEachTabsHistory() {
    state.select(TopLevelDestination.TOOLS)
    state.navigate(DetailKey)
    state.select(TopLevelDestination.SETTINGS)
    assertEquals(listOf(DashboardKey, SettingsKey), state.backStack)

    state.select(TopLevelDestination.TOOLS)
    assertEquals(listOf(DashboardKey, ToolsKey, DetailKey), state.backStack)
  }

  @Test
  fun selectingTheCurrentTab_returnsToItsRoot() {
    state.select(TopLevelDestination.TOOLS)
    state.navigate(DetailKey)
    state.navigate(DetailKey)

    state.select(TopLevelDestination.TOOLS)

    assertEquals(listOf(DashboardKey, ToolsKey), state.backStack)
  }

  @Test
  fun back_popsThenReturnsToTheDashboard() {
    state.select(TopLevelDestination.TOOLS)
    state.navigate(DetailKey)

    state.back()
    assertEquals(listOf(DashboardKey, ToolsKey), state.backStack)

    state.back()
    assertEquals(TopLevelDestination.DASHBOARD, state.current)
    assertEquals(listOf<NavKey>(DashboardKey), state.backStack)
  }

  @Test
  fun back_onTheDashboardRoot_doesNothing() {
    state.back()

    assertEquals(listOf<NavKey>(DashboardKey), state.backStack)
  }

  @Test
  fun back_withinTheDashboard_pops() {
    state.navigate(DetailKey)
    state.back()

    assertEquals(listOf<NavKey>(DashboardKey), state.backStack)
  }

  private data object DetailKey : NavKey
}
