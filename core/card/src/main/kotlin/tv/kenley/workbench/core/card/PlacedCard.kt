package tv.kenley.workbench.core.card

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * A card on screen: where it's placed, its type and its state, paired so [T] stays known. Lists of
 * them are `List<PlacedCard<*>>`.
 */
data class PlacedCard<T>(
  val instance: CardInstance,
  val type: CardType<T>,
  val state: CardState<T>,
) {
  /** The card in its frame. */
  @Composable
  fun Show(onAction: (CardAction) -> Unit, editing: (@Composable () -> Unit)? = null) {
    CardFrame(this, onAction, editing = editing)
  }
}

/** [instance]'s state as it changes. */
fun <T> CardType<T>.place(instance: CardInstance): Flow<PlacedCard<T>> =
  state(instance).map { PlacedCard(instance, this, it) }
