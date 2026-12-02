package tv.kenley.workbench.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import tv.kenley.workbench.core.local.BoardAccess
import tv.kenley.workbench.core.local.BoardSearch
import tv.kenley.workbench.core.local.LocalBoard

/**
 * What the boards section shows.
 *
 * @property search the search so far, or null before it has started.
 * @property needsPermission whether Android must grant local network access first (Android 17+).
 * @property access where this phone stands with each board, by name; missing while it's checked.
 */
data class LocalBoardsState(
  val search: BoardSearch? = null,
  val needsPermission: Boolean = false,
  val access: Map<String, BoardAccess> = emptyMap(),
)

/** What the person asked of the boards section. */
sealed interface BoardsAction {
  data object AllowLocalNetwork : BoardsAction

  data object SearchAgain : BoardsAction

  data class SignIn(val board: LocalBoard, val password: String) : BoardsAction

  data class Forget(val board: LocalBoard) : BoardsAction

  /** Tries the board again after it couldn't be reached. */
  data class Check(val board: LocalBoard) : BoardsAction
}

/** Helios boards serving their console on this network (Helios LLD 13). */
@Composable
internal fun LocalBoardsSection(state: LocalBoardsState, onAction: (BoardsAction) -> Unit) {
  Text(stringResource(R.string.boards_title), style = MaterialTheme.typography.titleMedium)
  val search = state.search
  when {
    state.needsPermission -> {
      Body(stringResource(R.string.boards_permission))
      Button(onClick = { onAction(BoardsAction.AllowLocalNetwork) }) {
        Text(stringResource(R.string.boards_allow))
      }
    }
    search is BoardSearch.Failed -> {
      Body(stringResource(R.string.boards_failed))
      TextButton(onClick = { onAction(BoardsAction.SearchAgain) }) {
        Text(stringResource(R.string.boards_search_again))
      }
    }
    search == null || (search is BoardSearch.Found && search.boards.isEmpty()) ->
      Body(stringResource(R.string.boards_searching))
    search is BoardSearch.Found ->
      for (board in search.boards) BoardRow(board, state.access[board.name], onAction)
  }
}

@Composable
private fun BoardRow(board: LocalBoard, access: BoardAccess?, onAction: (BoardsAction) -> Unit) {
  var askingPassword by remember { mutableStateOf(false) }
  Column {
    Text(board.name, style = MaterialTheme.typography.bodyLarge)
    Text(
      stringResource(R.string.boards_address, board.host, board.port),
      style = MaterialTheme.typography.bodySmall,
    )
    Text(accessText(access), style = MaterialTheme.typography.bodyMedium)
    when (access) {
      null -> Unit
      BoardAccess.SignedIn ->
        TextButton(onClick = { onAction(BoardsAction.Forget(board)) }) {
          Text(stringResource(R.string.boards_forget))
        }
      BoardAccess.NoPassword,
      BoardAccess.WrongPassword,
      is BoardAccess.Wait ->
        TextButton(onClick = { askingPassword = true }) {
          Text(stringResource(R.string.boards_sign_in))
        }
      BoardAccess.Unreachable,
      is BoardAccess.Failed ->
        TextButton(onClick = { onAction(BoardsAction.Check(board)) }) {
          Text(stringResource(R.string.boards_try_again))
        }
    }
  }
  if (askingPassword) {
    PasswordDialog(
      board = board,
      onSignIn = {
        askingPassword = false
        onAction(BoardsAction.SignIn(board, it))
      },
      onDismiss = { askingPassword = false },
    )
  }
}

@Composable
private fun PasswordDialog(board: LocalBoard, onSignIn: (String) -> Unit, onDismiss: () -> Unit) {
  val password = rememberTextFieldState()
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.boards_password_title, board.name)) },
    text = {
      OutlinedSecureTextField(
        state = password,
        label = { Text(stringResource(R.string.boards_password)) },
      )
    },
    confirmButton = {
      TextButton(
        onClick = { onSignIn(password.text.toString()) },
        enabled = password.text.isNotEmpty(),
      ) {
        Text(stringResource(R.string.boards_sign_in))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.boards_cancel)) }
    },
  )
}

@Composable
private fun accessText(access: BoardAccess?): String =
  when (access) {
    null -> stringResource(R.string.boards_checking)
    BoardAccess.NoPassword -> stringResource(R.string.boards_no_password)
    BoardAccess.SignedIn -> stringResource(R.string.boards_signed_in)
    BoardAccess.WrongPassword -> stringResource(R.string.boards_wrong_password)
    is BoardAccess.Wait ->
      access.seconds?.let { stringResource(R.string.boards_wait_seconds, it) }
        ?: stringResource(R.string.boards_wait)
    BoardAccess.Unreachable -> stringResource(R.string.boards_unreachable)
    is BoardAccess.Failed -> stringResource(R.string.boards_failed_status, access.status)
  }

@Composable
private fun Body(text: String) {
  Text(text, style = MaterialTheme.typography.bodyLarge)
}
