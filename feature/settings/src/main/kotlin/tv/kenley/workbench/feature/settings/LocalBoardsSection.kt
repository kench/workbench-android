package tv.kenley.workbench.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import tv.kenley.workbench.core.local.BoardSearch

/**
 * What the boards section shows.
 *
 * @property search the search so far, or null before it has started.
 * @property needsPermission whether Android must grant local network access first (Android 17+).
 */
data class LocalBoardsState(val search: BoardSearch? = null, val needsPermission: Boolean = false)

/** What the person asked of the boards section. */
enum class BoardsAction {
  AllowLocalNetwork,
  SearchAgain,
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
      for (board in search.boards) {
        Column {
          Text(board.name, style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.boards_address, board.host, board.port),
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
  }
}

@Composable
private fun Body(text: String) {
  Text(text, style = MaterialTheme.typography.bodyLarge)
}
