package tv.kenley.workbench.feature.toolmdlverify

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import tv.kenley.workbench.core.tool.Navigator

class MdlVerifyToolTest {
  private val tool = MdlVerifyTool()

  @Test
  fun describesTheVerifier() {
    assertEquals("identity.mdl-verify", tool.id.value)
    assertEquals(R.string.tool_mdl_verify_title, tool.title)
    assertEquals(R.string.tool_mdl_verify_description, tool.description)
    assertEquals(R.drawable.ic_tool_mdl_verify, tool.icon)
    assertEquals(MdlVerifyKey, tool.entryKey)
  }

  @Test
  fun entries_handleTheEntryKey() {
    val provider = entryProvider<NavKey> { with(tool) { entries(NoOpNavigator) } }

    assertEquals(MdlVerifyKey.toString(), provider(MdlVerifyKey).contentKey.toString())
  }
}

private object NoOpNavigator : Navigator {
  override fun navigate(key: NavKey) = Unit

  override fun back() = Unit
}
