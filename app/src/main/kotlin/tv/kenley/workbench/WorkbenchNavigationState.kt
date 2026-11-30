package tv.kenley.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import tv.kenley.workbench.core.tool.Navigator

/**
 * One back stack per top-level destination (Workbench LLD 1, section 6.2). The displayed back stack
 * is the Dashboard's, with the selected tab's stack on top, so Back from another tab's root returns
 * to the Dashboard.
 *
 * [stacks] must hold a non-empty list for every destination, starting with its root key.
 */
@Stable
class WorkbenchNavigationState(
  private val stacks: Map<TopLevelDestination, MutableList<NavKey>>,
  private val selected: MutableState<TopLevelDestination>,
) : Navigator {
  val current: TopLevelDestination
    get() = selected.value

  /** What `NavDisplay` shows. */
  val backStack: List<NavKey>
    get() {
      val start = stacks.getValue(START)
      return if (current == START) start.toList() else start + stacks.getValue(current)
    }

  /** Shows [destination]. Selecting the current tab again goes back to its root. */
  fun select(destination: TopLevelDestination) {
    if (destination == current) {
      val stack = stacks.getValue(destination)
      while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
    selected.value = destination
  }

  override fun navigate(key: NavKey) {
    stacks.getValue(current).add(key)
  }

  override fun back() {
    val stack = stacks.getValue(current)
    when {
      stack.size > 1 -> stack.removeAt(stack.lastIndex)
      current != START -> selected.value = START
    }
  }

  companion object {
    val START = TopLevelDestination.DASHBOARD
  }
}

/** Navigation state that survives configuration changes and process death. */
@Composable
fun rememberWorkbenchNavigationState(): WorkbenchNavigationState {
  val stacks: Map<TopLevelDestination, MutableList<NavKey>> =
    TopLevelDestination.entries.associateWith { rememberNavBackStack(it.rootKey) }
  val selected = rememberSaveable { mutableStateOf(WorkbenchNavigationState.START) }
  return remember(selected) { WorkbenchNavigationState(stacks, selected) }
}
