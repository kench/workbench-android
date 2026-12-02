package tv.kenley.workbench.feature.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.kenley.workbench.core.ui.WorkbenchScreen

/** The dashboard, wired to its [DashboardViewModel]. */
@Composable
fun DashboardRoute(
  onOpenDevice: (String) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: DashboardViewModel = hiltViewModel(),
) {
  val devices by viewModel.devices.collectAsStateWithLifecycle()
  DashboardScreen(
    devices = devices,
    onRetryDevices = viewModel::reload,
    onOpenDevice = onOpenDevice,
    modifier = modifier,
  )
}

/** The dashboard's cards (Workbench LLD 3, section 2). */
@Composable
fun DashboardScreen(
  devices: DevicesCardState,
  onRetryDevices: () -> Unit,
  onOpenDevice: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  WorkbenchScreen(title = stringResource(R.string.dashboard_title), modifier = modifier) {
    DevicesCard(state = devices, onRetry = onRetryDevices, onOpenDevice = onOpenDevice)
  }
}
