package tv.kenley.workbench.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.ui.theme.WorkbenchTheme

/** A card a widget can show, and its type's title. */
data class WidgetChoice(val template: CardTemplate, val title: Int)

/** Every card [types] offer now, in type order. */
fun widgetChoices(types: Collection<CardType<*>>): Flow<List<WidgetChoice>> {
  val sorted = types.sortedBy { it.id.value }
  if (sorted.isEmpty()) return flowOf(emptyList())
  return combine(
    sorted.map { type ->
      type.templates().map { list -> list.map { WidgetChoice(it, type.title) } }
    },
  ) {
    it.toList().flatten()
  }
}

/**
 * Asks which card a new Workbench card widget shows (Workbench LLD 3, section 6.1), and keeps the
 * choice in the widget's own state.
 */
@AndroidEntryPoint
class CardWidgetConfigureActivity : ComponentActivity() {
  @Inject lateinit var types: Set<@JvmSuppressWildcards CardType<*>>

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val widgetId =
      intent
        ?.extras
        ?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        ?: AppWidgetManager.INVALID_APPWIDGET_ID
    // Backing out leaves no widget behind.
    setResult(RESULT_CANCELED)
    if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
      finish()
      return
    }
    setContent {
      WorkbenchTheme {
        val choices by remember { widgetChoices(types) }.collectAsState(emptyList())
        CardPicker(choices) { choose(widgetId, it) }
      }
    }
  }

  private fun choose(widgetId: Int, choice: WidgetChoice) {
    lifecycleScope.launch {
      val glanceId =
        GlanceAppWidgetManager(this@CardWidgetConfigureActivity).getGlanceIdBy(widgetId)
      val card = CardInstance.of(choice.template, CardSize.Small)
      updateAppWidgetState(this@CardWidgetConfigureActivity, glanceId) {
        it[CARD_KEY] = Json.encodeToString(CardInstance.serializer(), card)
      }
      CardWidget().update(this@CardWidgetConfigureActivity, glanceId)
      setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
      finish()
    }
  }
}

/** The cards to choose from. */
@Composable
fun CardPicker(choices: List<WidgetChoice>, onChoose: (WidgetChoice) -> Unit) {
  Surface {
    Column(
      modifier =
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(16.dp)
          .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        stringResource(R.string.widget_pick_title),
        style = MaterialTheme.typography.headlineSmall,
      )
      if (choices.isEmpty()) Text(stringResource(R.string.widget_pick_none))
      for (choice in choices) {
        TextButton(onClick = { onChoose(choice) }, modifier = Modifier.fillMaxWidth()) {
          val title = stringResource(choice.title)
          Text(choice.template.label?.let { "$title · $it" } ?: title)
        }
      }
    }
  }
}
