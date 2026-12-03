package tv.kenley.workbench.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.auth.AuthState.SignedOut.Reason
import tv.kenley.workbench.core.local.LOCAL_NETWORK_PERMISSION
import tv.kenley.workbench.core.local.needsLocalNetworkPermission
import tv.kenley.workbench.core.ui.WorkbenchScreen

/** Settings, wired to its [SettingsViewModel]. Theme options come in a later step. */
@Composable
fun SettingsRoute(
  modifier: Modifier = Modifier,
  viewModel: SettingsViewModel = hiltViewModel(),
) {
  val authState by viewModel.authState.collectAsStateWithLifecycle()
  val signIn =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      viewModel.onSignInResult(it.data)
    }
  val signOut =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
  val context = LocalContext.current
  var needsPermission by remember { mutableStateOf(needsLocalNetworkPermission(context)) }
  val askPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      needsPermission = !granted
      if (granted) viewModel.searchAgain()
    }
  val boards by viewModel.boards.collectAsStateWithLifecycle()
  val glance by viewModel.glanceOnSecondScreen.collectAsStateWithLifecycle()
  val access by viewModel.access.collectAsStateWithLifecycle()
  LaunchedEffect(viewModel) {
    viewModel.launches.collect { launch ->
      when (launch) {
        is AuthLaunch.SignIn -> signIn.launch(launch.intent)
        is AuthLaunch.SignOut -> signOut.launch(launch.intent)
      }
    }
  }
  SettingsScreen(
    authState = authState,
    onAccountAction = { action ->
      when (action) {
        AccountAction.SignIn -> viewModel.signIn()
        AccountAction.SignOut -> viewModel.signOut()
      }
    },
    boards = LocalBoardsState(boards, needsPermission, access),
    onBoardsAction = { action ->
      when (action) {
        BoardsAction.AllowLocalNetwork -> askPermission.launch(LOCAL_NETWORK_PERMISSION)
        BoardsAction.SearchAgain -> viewModel.searchAgain()
        is BoardsAction.SignIn -> viewModel.signIn(action.board, action.password)
        is BoardsAction.Forget -> viewModel.forget(action.board)
        is BoardsAction.Check -> viewModel.check(action.board)
      }
    },
    modifier = modifier,
    glance = GlanceOption(glance, viewModel::setGlanceOnSecondScreen),
  )
}

/** The glance screen's setting: whether it's on a second screen, and how to change that. */
data class GlanceOption(val onSecondScreen: Boolean = false, val onChange: (Boolean) -> Unit = {})

/** What the person asked of the account section. */
enum class AccountAction {
  SignIn,
  SignOut,
}

// One state and callback per section, each defaulted but the account's.
@Suppress("LongParameterList")
@Composable
fun SettingsScreen(
  authState: AuthState,
  onAccountAction: (AccountAction) -> Unit,
  modifier: Modifier = Modifier,
  boards: LocalBoardsState = LocalBoardsState(),
  onBoardsAction: (BoardsAction) -> Unit = {},
  glance: GlanceOption = GlanceOption(),
) {
  WorkbenchScreen(title = stringResource(R.string.settings_title), modifier = modifier) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.settings_account),
        style = MaterialTheme.typography.titleMedium,
      )
      Text(text = accountSummary(authState), style = MaterialTheme.typography.bodyLarge)
      when (authState) {
        is AuthState.SignedOut ->
          Button(onClick = { onAccountAction(AccountAction.SignIn) }) {
            Text(stringResource(R.string.settings_sign_in))
          }
        is AuthState.SignedIn ->
          OutlinedButton(onClick = { onAccountAction(AccountAction.SignOut) }) {
            Text(stringResource(R.string.settings_sign_out))
          }
        AuthState.Loading,
        AuthState.NotConfigured -> Unit
      }
      LocalBoardsSection(boards, onBoardsAction)
      GlanceSection(glance)
    }
  }
}

@Composable
private fun GlanceSection(option: GlanceOption) {
  Text(
    text = stringResource(R.string.settings_glance),
    style = MaterialTheme.typography.titleMedium,
  )
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .toggleable(
          value = option.onSecondScreen,
          role = Role.Switch,
          onValueChange = option.onChange,
        ),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(stringResource(R.string.settings_glance_second_screen))
      Text(
        stringResource(R.string.settings_glance_second_screen_detail),
        style = MaterialTheme.typography.bodySmall,
      )
    }
    Switch(checked = option.onSecondScreen, onCheckedChange = null)
  }
}

@Composable
private fun accountSummary(state: AuthState): String =
  when (state) {
    AuthState.Loading -> stringResource(R.string.settings_account_loading)
    AuthState.NotConfigured -> stringResource(R.string.settings_account_not_configured)
    is AuthState.SignedOut ->
      when (state.reason) {
        Reason.None -> stringResource(R.string.settings_account_signed_out)
        Reason.SignInFailed -> stringResource(R.string.settings_account_sign_in_failed)
        Reason.SessionExpired -> stringResource(R.string.settings_account_session_expired)
      }
    is AuthState.SignedIn ->
      state.account.displayName?.let { stringResource(R.string.settings_account_signed_in, it) }
        ?: stringResource(R.string.settings_account_signed_in_unnamed)
  }
