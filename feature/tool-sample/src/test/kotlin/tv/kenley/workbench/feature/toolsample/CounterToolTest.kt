package tv.kenley.workbench.feature.toolsample

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import tv.kenley.workbench.core.tool.Navigator

class CounterToolTest {
  private val tool = CounterTool()

  @Test
  fun describesTheCounter() {
    assertEquals("sample.counter", tool.id.value)
    assertEquals(R.string.tool_sample_counter_title, tool.title)
    assertEquals(R.string.tool_sample_counter_description, tool.description)
    assertEquals(R.drawable.ic_tool_sample_counter, tool.icon)
    assertEquals(CounterKey, tool.entryKey)
  }

  @Test
  fun entries_handleTheEntryKey() {
    val provider = entryProvider<NavKey> { with(tool) { entries(NoOpNavigator) } }

    assertEquals(CounterKey.toString(), provider(CounterKey).contentKey.toString())
  }
}

private object NoOpNavigator : Navigator {
  override fun navigate(key: NavKey) = Unit

  override fun back() = Unit
}
