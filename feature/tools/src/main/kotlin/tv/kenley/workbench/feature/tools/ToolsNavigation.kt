package tv.kenley.workbench.feature.tools

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import tv.kenley.workbench.core.tool.Navigator
import tv.kenley.workbench.core.tool.Tool

/** The Tools tab's root: the list of tools. */
@Serializable data object ToolsKey : NavKey

/** Adds the tool list and every tool's own screens to the app's entry provider. */
fun EntryProviderScope<NavKey>.toolsEntries(tools: Set<Tool>, navigator: Navigator) {
  val sorted = tools.sortedBy { it.id.value }
  entry<ToolsKey> { ToolListScreen(tools = sorted, onOpen = { navigator.navigate(it.entryKey) }) }
  sorted.forEach { tool -> with(tool) { entries(navigator) } }
}
