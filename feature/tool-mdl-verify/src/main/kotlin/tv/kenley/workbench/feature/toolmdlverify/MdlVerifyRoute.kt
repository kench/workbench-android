package tv.kenley.workbench.feature.toolmdlverify

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import tv.kenley.workbench.core.ui.WorkbenchScreen

private val PERMISSIONS =
  arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.BLUETOOTH_SCAN,
    Manifest.permission.BLUETOOTH_CONNECT,
    Manifest.permission.BLUETOOTH_ADVERTISE,
  )

/** The verifier wired to its ViewModel, the camera and the runtime permissions it needs. */
@Composable
fun MdlVerifyRoute(
  modifier: Modifier = Modifier,
  viewModel: MdlVerifyViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  if (!hasPlayServices(context)) {
    WorkbenchScreen(title = stringResource(R.string.tool_mdl_verify_title), modifier = modifier) {
      Text(stringResource(R.string.tool_mdl_verify_needs_play_services))
    }
    return
  }
  val state by viewModel.state.collectAsStateWithLifecycle()
  var denied by remember { mutableStateOf(false) }
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants
      ->
      denied = !grants.values.all { it }
      if (!denied) viewModel.startScan()
    }
  MdlVerifyScreen(
    state = state,
    onScan = {
      if (hasPermissions(context)) viewModel.startScan() else launcher.launch(PERMISSIONS)
    },
    onCancel = viewModel::cancel,
    scanner = { QrScanner(onQrScanned = viewModel::onQrScanned) },
    modifier = modifier,
  )
  if (denied) Text(stringResource(R.string.tool_mdl_verify_needs_permissions))
}

private fun hasPermissions(context: Context): Boolean = PERMISSIONS.all {
  ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

// AGENTS.md: Play Services only behind an availability check. Unbundled ML Kit needs it.
private fun hasPlayServices(context: Context): Boolean =
  GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) ==
    ConnectionResult.SUCCESS
