package tv.kenley.workbench.feature.glance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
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
import tv.kenley.workbench.core.card.glanceSize

/** Wider than this, the glance screen shows two columns (Workbench LLD 3, section 5). */
private const val TWO_COLUMNS_DP = 400

/** The glance screen, wired to its [GlanceViewModel]. */
@Composable
fun GlanceRoute(
  onOpen: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
  unfoldHint: Boolean = true,
  viewModel: GlanceViewModel = hiltViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  GlanceScreen(state, onOpen, modifier, unfoldHint)
}

/**
 * The pinned cards at their glance size, in larger type, in one column or two once the window is
 * wider than 400dp. Opening a card asks [onOpen] to show it on the main screen and, with
 * [unfoldHint], says to unfold.
 */
@Composable
fun GlanceScreen(
  state: GlanceState,
  onOpen: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
  unfoldHint: Boolean = true,
) {
  var opened by rememberSaveable { mutableStateOf(false) }
  MaterialTheme(typography = MaterialTheme.typography.oneStepUp()) {
    BoxWithConstraints(
      modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      val cards = state.cards
      when {
        cards == null -> Unit
        cards.isEmpty() -> Hint(R.string.glance_nothing_pinned)
        else ->
          LazyVerticalGrid(
            columns = GridCells.Fixed(if (maxWidth > TWO_COLUMNS_DP.dp) 2 else 1),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (opened) item { Hint(R.string.glance_unfold) }
            items(cards, key = { it.instance.instanceId }) { card ->
              card
                .atSize(glanceSize(card.type))
                .Show(
                  onAction = { action ->
                    if (action is CardAction.Open) {
                      opened = unfoldHint
                      onOpen(action.key)
                    }
                  },
                )
            }
          }
      }
    }
  }
}

@Composable
private fun Hint(text: Int) {
  Text(
    stringResource(text),
    style = MaterialTheme.typography.bodyLarge,
    modifier = Modifier.padding(12.dp),
  )
}

/** Each style one step larger: the glance screen is read from further away (LLD 1, section 7.5). */
private fun Typography.oneStepUp() =
  copy(
    titleMedium = titleLarge,
    bodySmall = bodyMedium,
    bodyMedium = bodyLarge,
    bodyLarge = titleMedium.copy(fontWeight = bodyLarge.fontWeight),
    labelLarge = titleSmall,
  )
