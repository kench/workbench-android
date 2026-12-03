package tv.kenley.workbench.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import tv.kenley.workbench.core.card.CardAction
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.PlacedCard
import tv.kenley.workbench.core.ui.WorkbenchScreen

/** The dashboard, wired to its [DashboardViewModel]. [onOpen] opens a card's screen. */
@Composable
fun DashboardRoute(
  onOpen: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: DashboardViewModel = hiltViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  DashboardScreen(state, viewModel::onAction, onOpen, modifier)
}

/**
 * The dashboard's cards (Workbench LLD 3, section 2.3). Edit mode is a button, not a long press
 * (LLD 1, section 9): it adds, removes, moves, resizes and pins cards.
 */
@Composable
fun DashboardScreen(
  state: DashboardState,
  onAction: (DashboardAction) -> Unit,
  onOpen: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
) {
  var adding by rememberSaveable { mutableStateOf(false) }
  WorkbenchScreen(title = stringResource(R.string.dashboard_title), modifier = modifier) {
    Toolbar(state, onAction)
    Cards(state, onAction, onOpen, onAdd = { adding = true })
  }
  if (adding && state.editing) {
    AddCard(
      state.addable,
      onAdd = {
        adding = false
        onAction(DashboardAction.Add(it.template))
      },
      onDismiss = { adding = false },
    )
  }
}

@Composable
private fun Toolbar(state: DashboardState, onAction: (DashboardAction) -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    TextButton(onClick = { onAction(DashboardAction.Refresh()) }, enabled = !state.refreshing) {
      Text(
        stringResource(
          if (state.refreshing) R.string.devices_refreshing else R.string.dashboard_refresh,
        ),
      )
    }
    TextButton(onClick = { onAction(DashboardAction.Edit(!state.editing)) }) {
      Text(
        stringResource(if (state.editing) R.string.dashboard_done else R.string.dashboard_edit),
      )
    }
  }
}

/** The cards, with their edit controls and Add a card while editing. */
@Composable
private fun Cards(
  state: DashboardState,
  onAction: (DashboardAction) -> Unit,
  onOpen: (NavKey) -> Unit,
  onAdd: () -> Unit,
) {
  Column(
    modifier = Modifier.verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (state.cards.isEmpty()) Message(R.string.dashboard_empty)
    state.cards.forEachIndexed { index, card ->
      card.Show(
        onAction = { action ->
          when (action) {
            is CardAction.Open -> onOpen(action.key)
            CardAction.Refresh -> onAction(DashboardAction.Refresh(card.instance))
          }
        },
        editing =
          if (state.editing) {
            {
              EditControls(
                card,
                first = index == 0,
                last = index == state.cards.lastIndex,
                onAction,
              )
            }
          } else {
            null
          },
      )
    }
    if (state.editing) {
      OutlinedButton(onClick = onAdd, enabled = state.addable.isNotEmpty()) {
        Text(stringResource(R.string.dashboard_add))
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditControls(
  card: PlacedCard<*>,
  first: Boolean,
  last: Boolean,
  onAction: (DashboardAction) -> Unit,
) {
  val id = card.instance.instanceId
  val sizes = card.type.sizes.sorted()
  val next = sizes[(sizes.indexOf(card.instance.size) + 1) % sizes.size]
  FlowRow(modifier = Modifier.fillMaxWidth()) {
    TextButton(onClick = { onAction(DashboardAction.Move(id, -1)) }, enabled = !first) {
      Text(stringResource(R.string.dashboard_move_up))
    }
    TextButton(onClick = { onAction(DashboardAction.Move(id, 1)) }, enabled = !last) {
      Text(stringResource(R.string.dashboard_move_down))
    }
    TextButton(onClick = { onAction(DashboardAction.Resize(id, next)) }, enabled = sizes.size > 1) {
      Text(stringResource(R.string.dashboard_size, stringResource(card.instance.size.text())))
    }
    TextButton(onClick = { onAction(DashboardAction.Pin(id, !card.instance.pinnedToGlance)) }) {
      Text(
        stringResource(
          if (card.instance.pinnedToGlance) R.string.dashboard_unpin else R.string.dashboard_pin,
        ),
      )
    }
    TextButton(onClick = { onAction(DashboardAction.Remove(id)) }) {
      Text(stringResource(R.string.dashboard_remove))
    }
  }
}

@Composable
private fun AddCard(cards: List<AddableCard>, onAdd: (AddableCard) -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dashboard_add)) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        for (card in cards) {
          TextButton(onClick = { onAdd(card) }, modifier = Modifier.fillMaxWidth()) {
            val title = stringResource(card.title)
            Text(
              card.template.label?.let { stringResource(R.string.dashboard_card_for, title, it) }
                ?: title,
              style = MaterialTheme.typography.bodyLarge,
            )
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.dashboard_cancel)) }
    },
  )
}

private fun CardSize.text(): Int =
  when (this) {
    CardSize.Small -> R.string.card_size_small
    CardSize.Medium -> R.string.card_size_medium
    CardSize.Large -> R.string.card_size_large
  }
