package tv.kenley.workbench.feature.toolsample

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import javax.inject.Inject
import kotlinx.serialization.Serializable
import tv.kenley.workbench.core.tool.Navigator
import tv.kenley.workbench.core.tool.Tool
import tv.kenley.workbench.core.tool.ToolId

/** The counter's screen. */
@Serializable data object CounterKey : NavKey

/**
 * A sample tool: a number with add, subtract and reset, kept in DataStore. It proves tool
 * registration, navigation and the coverage gate (Workbench LLD 3, section 4.2).
 */
class CounterTool @Inject constructor() : Tool {
  override val id = ToolId("sample.counter")
  override val title = R.string.tool_sample_counter_title
  override val description = R.string.tool_sample_counter_description
  override val icon = R.drawable.ic_tool_sample_counter
  override val entryKey: NavKey = CounterKey

  override fun EntryProviderScope<NavKey>.entries(navigator: Navigator) {
    entry<CounterKey> { CounterRoute() }
  }
}
