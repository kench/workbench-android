package tv.kenley.workbench.feature.dashboard

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import tv.kenley.workbench.core.ui.WorkbenchScreen

/** The dashboard. Cards arrive with the Helios work (Workbench LLD 3, section 2). */
@Composable
fun DashboardScreen(modifier: Modifier = Modifier) {
  WorkbenchScreen(title = stringResource(R.string.dashboard_title), modifier = modifier) {
    Text(
      text = stringResource(R.string.dashboard_empty),
      style = MaterialTheme.typography.bodyLarge,
    )
  }
}
