package tv.kenley.workbench.core.card

import androidx.compose.runtime.Composable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

  /** The same card drawn at [size], such as its glance size. */
  fun atSize(size: CardSize) = copy(instance = instance.copy(size = size))
}

/** The cards [instances] of the known [types] (by ID), with their states as they change. */
@OptIn(ExperimentalCoroutinesApi::class)
fun placedCards(
  types: Map<String, CardType<*>>,
  instances: Flow<List<CardInstance>>,
): Flow<List<PlacedCard<*>>> = instances.flatMapLatest { cards ->
  val placed = cards.mapNotNull { card -> types[card.typeId]?.place(card) }
  if (placed.isEmpty()) flowOf(emptyList()) else combine(placed) { it.toList() }
}

/** The size [type] is drawn at on the glance screen and in widgets: small if it can be. */
fun glanceSize(type: CardType<*>): CardSize =
  if (CardSize.Small in type.sizes) CardSize.Small else type.sizes.min()

/** [instance]'s state as it changes. */
fun <T> CardType<T>.place(instance: CardInstance): Flow<PlacedCard<T>> =
  state(instance).map { PlacedCard(instance, this, it) }
