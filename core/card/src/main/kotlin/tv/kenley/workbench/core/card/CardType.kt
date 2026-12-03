package tv.kenley.workbench.core.card

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import java.time.Instant
import kotlinx.coroutines.flow.Flow

private val CARD_TYPE_ID_PATTERN = Regex("[a-z][a-z0-9-]*(\\.[a-z][a-z0-9-]*)+")

/**
 * A card type's stable ID, such as `helios.devices-overview`. Layouts store it, so it never changes
 * once a card ships.
 */
@JvmInline
value class CardTypeId(val value: String) {
  init {
    require(CARD_TYPE_ID_PATTERN.matches(value)) {
      "Card type IDs look like \"helios.devices-overview\", not \"$value\""
    }
  }

  override fun toString(): String = value
}

/** How much room a card gets: [Small] on the glance screen and in widgets. */
enum class CardSize {
  Small,
  Medium,
  Large,
}

/** What needs attention about a card's data. */
enum class CardNotice {
  NotSignedIn,
  SessionExpired,
  NotConfigured,
  /** The last refresh couldn't reach the service. */
  Offline,
  /** The last refresh got an error, or an answer that didn't match the contract. */
  Failed;

  /** Whether Retry can fix it. */
  val retryable: Boolean
    get() = this == Offline || this == Failed
}

/** A placed card's state. An error never hides cached data (HLD 7.3). */
sealed interface CardState<out T> {
  data object Loading : CardState<Nothing>

  /** [data] as of [updatedAt], with a [notice] if the last refresh failed. */
  data class Ready<out T>(
    val data: T,
    val updatedAt: Instant?,
    val notice: CardNotice? = null,
  ) : CardState<T>

  /** Nothing to show, because of [notice]. */
  data class Unavailable(val notice: CardNotice) : CardState<Nothing>
}

/** What a card asks the screen showing it to do. */
sealed interface CardAction {
  /** Opens [key] in the app. */
  data class Open(val key: androidx.navigation3.runtime.NavKey) : CardAction

  data object Refresh : CardAction
}

/** A card someone can add: a type, and the parameters that make it one card, such as a device. */
data class CardTemplate(
  val typeId: CardTypeId,
  val params: Map<String, String> = emptyMap(),
  /** What tells it apart from other cards of its type, such as the device's name. */
  val label: String? = null,
)

/**
 * A kind of card, registered with Hilt `@IntoSet` as a `CardType<*>` (Workbench LLD 3, section
 * 2.1). [T] is the data it shows. The frame around it (title, notices, Retry, when it was updated)
 * is [CardFrame]'s, so [Content] only draws [T].
 */
interface CardType<T> {
  val id: CardTypeId

  @get:StringRes val title: Int

  /** The sizes it can be drawn at. Never empty. */
  val sizes: Set<CardSize>

  /** The cards of this type someone can add now, such as one per device. */
  fun templates(): Flow<List<CardTemplate>>

  /** The state of one placed card. */
  fun state(instance: CardInstance): Flow<CardState<T>>

  /**
   * Brings [instance]'s data up to date: always if [force], else only if it's old. Returns when
   * done. Failures show in [state].
   */
  suspend fun refresh(instance: CardInstance, force: Boolean)

  /** What to say about [notice]. Override to name the service. */
  @StringRes fun noticeText(notice: CardNotice): Int = notice.defaultText()

  /**
   * [data] as a few short lines of text for a home screen widget at [size] (small or medium), in
   * [resources]' language. Widgets draw text only, so cards needn't know Jetpack Glance.
   */
  fun widgetLines(data: T, size: CardSize, resources: Resources): List<String> = emptyList()

  /** The card's body for [data] at [size]. A pure function of its arguments. */
  @Composable fun Content(data: T, size: CardSize, onAction: (CardAction) -> Unit)
}

@StringRes
private fun CardNotice.defaultText(): Int =
  when (this) {
    CardNotice.NotSignedIn -> R.string.card_not_signed_in
    CardNotice.SessionExpired -> R.string.card_session_expired
    CardNotice.NotConfigured -> R.string.card_not_configured
    CardNotice.Offline -> R.string.card_offline
    CardNotice.Failed -> R.string.card_failed
  }
