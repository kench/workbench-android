package tv.kenley.workbench.feature.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import tv.kenley.workbench.core.tool.Tool
import tv.kenley.workbench.core.ui.WorkbenchScreen

/** Lists [tools]. Selecting one calls [onOpen]. */
@Composable
fun ToolListScreen(tools: List<Tool>, onOpen: (Tool) -> Unit, modifier: Modifier = Modifier) {
  WorkbenchScreen(title = stringResource(R.string.tools_title), modifier = modifier) {
    if (tools.isEmpty()) {
      Text(text = stringResource(R.string.tools_empty), style = MaterialTheme.typography.bodyLarge)
    } else {
      LazyColumn {
        items(tools, key = { it.id.value }) { tool ->
          ListItem(
            headlineContent = { Text(stringResource(tool.title)) },
            supportingContent = { Text(stringResource(tool.description)) },
            leadingContent = { Icon(painterResource(tool.icon), contentDescription = null) },
            modifier = Modifier.clickable { onOpen(tool) },
          )
        }
      }
    }
  }
}
