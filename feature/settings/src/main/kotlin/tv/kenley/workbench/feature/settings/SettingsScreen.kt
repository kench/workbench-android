package tv.kenley.workbench.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import tv.kenley.workbench.core.ui.WorkbenchScreen

/** Settings. Theme, sign-in and glance options come in later steps. */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
  WorkbenchScreen(title = stringResource(R.string.settings_title), modifier = modifier) {
    Text(
      text = stringResource(R.string.settings_empty),
      style = MaterialTheme.typography.bodyLarge,
    )
  }
}
