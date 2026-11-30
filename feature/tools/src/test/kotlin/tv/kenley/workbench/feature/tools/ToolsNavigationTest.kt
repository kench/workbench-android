package tv.kenley.workbench.feature.tools

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.tool.Navigator
import tv.kenley.workbench.core.tool.Tool
import tv.kenley.workbench.core.tool.ToolId

@RunWith(AndroidJUnit4::class)
class ToolsNavigationTest {
  @get:Rule val composeTestRule = createComposeRule()

  private val navigator = RecordingNavigator()

  @Test
  fun toolsKey_listsToolsAndOpensOne() {
    val tool = FakeTool()
    val entry = entryProvider<NavKey> { toolsEntries(setOf(tool), navigator) }(ToolsKey)

    composeTestRule.setContent { entry.Content() }
    composeTestRule.onNodeWithText("Tools").assertIsDisplayed()
    composeTestRule.onNodeWithText("Paste").assertIsDisplayed()
    composeTestRule.onNodeWithText("Copy").performClick()

    assertEquals(listOf<NavKey>(FakeKey), navigator.opened)
  }

  @Test
  fun toolKeys_areHandledByTheTool() {
    val entry = entryProvider<NavKey> { toolsEntries(setOf(FakeTool()), navigator) }(FakeKey)

    composeTestRule.setContent { entry.Content() }

    composeTestRule.onNodeWithText("Fake tool screen").assertIsDisplayed()
  }

  @Test
  fun noTools_showsEmptyState() {
    val entry = entryProvider<NavKey> { toolsEntries(emptySet(), navigator) }(ToolsKey)

    composeTestRule.setContent { entry.Content() }

    composeTestRule.onNodeWithText("No tools are installed.").assertIsDisplayed()
  }
}

private data object FakeKey : NavKey

private class FakeTool : Tool {
  override val id = ToolId("test.fake")
  // Framework resources: unit tests have no resources of their own.
  override val title = android.R.string.copy
  override val description = android.R.string.paste
  override val icon = android.R.drawable.ic_menu_add
  override val entryKey: NavKey = FakeKey

  override fun EntryProviderScope<NavKey>.entries(navigator: Navigator) {
    entry<FakeKey> { Text("Fake tool screen") }
  }
}

private class RecordingNavigator : Navigator {
  val opened = mutableListOf<NavKey>()

  override fun navigate(key: NavKey) {
    opened += key
  }

  override fun back() = Unit
}
