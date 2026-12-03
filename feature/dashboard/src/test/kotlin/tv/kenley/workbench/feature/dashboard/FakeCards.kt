package tv.kenley.workbench.feature.dashboard

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import tv.kenley.workbench.core.card.CardAction
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.card.CardTypeId

/**
 * A card type for [id] whose cards show their `name` param, with a template per name in
 * [templates]. Refreshes are noted as `instanceId:force`, and wait for [gate] if it's set.
 */
class NamedCard(
  id: String,
  override val sizes: Set<CardSize> = CardSize.entries.toSet(),
  val templates: MutableStateFlow<List<String>> = MutableStateFlow(emptyList()),
) : CardType<String> {
  override val id = CardTypeId(id)
  override val title = R.string.devices_title
  val refreshes = mutableListOf<String>()
  var gate: CompletableDeferred<Unit>? = null

  override fun templates(): Flow<List<CardTemplate>> = templates.map { names ->
    names.map { CardTemplate(id, mapOf("name" to it), it) }
  }

  override fun state(instance: CardInstance): Flow<CardState<String>> =
    MutableStateFlow(CardState.Ready(instance.params["name"] ?: id.value, fetchedAt))

  override suspend fun refresh(instance: CardInstance, force: Boolean) {
    refreshes += "${instance.instanceId}:$force"
    gate?.await()
  }

  @Composable
  override fun Content(data: String, size: CardSize, onAction: (CardAction) -> Unit) {
    Text("$data ($size)")
  }
}
