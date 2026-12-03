package tv.kenley.workbench.widget

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.Date
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.card.place

/** Below this width a widget shows a card's small lines. */
private val MEDIUM_WIDTH = 200.dp
private val SMALL = DpSize(110.dp, 40.dp)
private val MEDIUM = DpSize(MEDIUM_WIDTH, 110.dp)

/** The per-widget key holding a Workbench card widget's card, as JSON. */
internal val CARD_KEY = stringPreferencesKey("card")

/** What widgets need from the app, since Hilt can't inject a GlanceAppWidget. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
  fun cardTypes(): Set<@JvmSuppressWildcards CardType<*>>
}

/**
 * A widget showing one card (Workbench LLD 3, section 6) as text, from the cache only: it never
 * calls the network. A tap opens Workbench.
 */
abstract class WorkbenchWidget : GlanceAppWidget() {
  override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM))
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  /** The card this widget shows, from its [state], or null if none is chosen yet. */
  abstract fun card(state: Preferences): CardInstance?

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val types =
      EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        .cardTypes()
        .associateBy { it.id.value }
    provideContent {
      val card = card(currentState())
      val models = remember(card) { models(card, types, context) }
      val loading =
        message(
          context.getString(R.string.widget_card_name),
          context.getString(R.string.widget_loading),
        )
      val model by models.collectAsState(loading)
      GlanceTheme { WidgetContent(model) }
    }
  }
}

/** [card]'s widget as its cached state changes, or a message saying why there's none. */
internal fun models(
  card: CardInstance?,
  types: Map<String, CardType<*>>,
  context: Context,
): Flow<WidgetModel> {
  val title = context.getString(R.string.widget_card_name)
  val type = card?.let { types[it.typeId] }
  return when {
    card == null -> flowOf(message(title, context.getString(R.string.widget_pick)))
    type == null -> flowOf(message(title, context.getString(R.string.widget_gone)))
    else -> type.place(card).map { widgetModel(it, context.resources) }
  }
}

/** A Workbench card widget: the card picked when it was added, kept in its own state. */
class CardWidget : WorkbenchWidget() {
  override fun card(state: Preferences): CardInstance? =
    state[CARD_KEY]?.let { runCatching { Json.decodeFromString<CardInstance>(it) }.getOrNull() }
}

/** The Helios overview widget: always the devices overview card. */
class OverviewWidget : WorkbenchWidget() {
  override fun card(state: Preferences) = OVERVIEW
}

/** The card the Helios overview widget shows. */
internal val OVERVIEW =
  CardInstance("widget-overview", "helios.devices-overview", size = CardSize.Small)

/** A card's text: its title, its lines for the widget's width, and when it was updated. */
@Composable
fun WidgetContent(model: WidgetModel) {
  val context = LocalContext.current
  val lines = if (LocalSize.current.width < MEDIUM_WIDTH) model.small else model.medium
  val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
  var modifier =
    GlanceModifier.fillMaxSize()
      .background(GlanceTheme.colors.widgetBackground)
      .cornerRadius(16.dp)
      .padding(12.dp)
  if (open != null) modifier = modifier.clickable(actionStartActivity(open))
  Column(modifier = modifier) {
    Text(
      model.title,
      style =
        TextStyle(
          fontWeight = FontWeight.Bold,
          fontSize = 14.sp,
          color = GlanceTheme.colors.onSurface,
        ),
      maxLines = 1,
    )
    for (line in lines) {
      Text(
        line,
        style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface),
        maxLines = 1,
      )
    }
    model.updatedAt?.let {
      Text(
        context.getString(
          R.string.widget_updated,
          DateFormat.getTimeFormat(context).format(Date.from(it)),
        ),
        style = TextStyle(fontSize = 11.sp, color = GlanceTheme.colors.onSurfaceVariant),
      )
    }
  }
}
