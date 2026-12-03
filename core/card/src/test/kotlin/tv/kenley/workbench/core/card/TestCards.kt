package tv.kenley.workbench.core.card

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.navigation3.runtime.NavKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.rules.TemporaryFolder

/** A Preferences DataStore in [folder], living as long as [scope]. */
fun testDataStore(folder: TemporaryFolder, scope: CoroutineScope): DataStore<Preferences> =
  PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "test.preferences_pb") }

object OpenedKey : NavKey

/** Shows its text, and opens [OpenedKey] from a button. */
class TextCard(
  override val sizes: Set<CardSize> = CardSize.entries.toSet(),
  val state: MutableStateFlow<CardState<String>> = MutableStateFlow(CardState.Loading),
) : CardType<String> {
  override val id = CardTypeId("test.text")
  override val title = android.R.string.dialog_alert_title
  val refreshes = mutableListOf<Pair<String, Boolean>>()

  override fun templates() = flowOf(listOf(CardTemplate(id)))

  override fun state(instance: CardInstance) = state

  override suspend fun refresh(instance: CardInstance, force: Boolean) {
    refreshes += instance.instanceId to force
  }

  @Composable
  override fun Content(data: String, size: CardSize, onAction: (CardAction) -> Unit) {
    Text("$data at $size")
    TextButton(onClick = { onAction(CardAction.Open(OpenedKey)) }) { Text("Open") }
  }
}

fun card(id: String, typeId: String = "test.text", size: CardSize = CardSize.Medium) =
  CardInstance(id, typeId, size = size)
