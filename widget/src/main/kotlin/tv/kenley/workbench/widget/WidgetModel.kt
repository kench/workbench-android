package tv.kenley.workbench.widget

import android.content.res.Resources
import java.time.Instant
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.PlacedCard
import tv.kenley.workbench.core.card.glanceSize

/**
 * What a widget shows: the card's title, its lines at each size the widget can be, and when its
 * data was updated. [small] and [medium] are the same while there's only a message to show.
 */
data class WidgetModel(
  val title: String,
  val small: List<String>,
  val medium: List<String>,
  val updatedAt: Instant? = null,
)

/** [card] as a widget, in [resources]' language. */
fun <T> widgetModel(card: PlacedCard<T>, resources: Resources): WidgetModel {
  val type = card.type
  val name = resources.getString(type.title)
  val title = card.instance.label?.let { "$name · $it" } ?: name
  return when (val state = card.state) {
    CardState.Loading -> message(title, resources.getString(R.string.widget_loading))
    is CardState.Unavailable -> message(title, resources.getString(type.noticeText(state.notice)))
    is CardState.Ready -> {
      val notice = listOfNotNull(state.notice?.let { resources.getString(type.noticeText(it)) })
      WidgetModel(
        title = title,
        small = notice + type.widgetLines(state.data, glanceSize(type), resources),
        medium = notice + type.widgetLines(state.data, mediumSize(type.sizes), resources),
        updatedAt = state.updatedAt,
      )
    }
  }
}

/** A widget showing only [text]. */
fun message(title: String, text: String) = WidgetModel(title, listOf(text), listOf(text))

private fun mediumSize(sizes: Set<CardSize>) =
  if (CardSize.Medium in sizes) CardSize.Medium else sizes.min()
