package tv.kenley.workbench.core.card

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** Data older than this is shown in amber (Workbench LLD 3, section 2.3). */
val STALE_AFTER: Duration = Duration.ofMinutes(30)

private val AMBER_LIGHT = Color(0xFF8A5100)
private val AMBER_DARK = Color(0xFFFFB95C)

/**
 * A card's frame: its title, then its content or why there's none, any notice with Retry, and when
 * its data was updated. [editing] adds the edit controls at the bottom.
 */
@Composable
fun <T> CardFrame(
  card: PlacedCard<T>,
  onAction: (CardAction) -> Unit,
  modifier: Modifier = Modifier,
  editing: (@Composable () -> Unit)? = null,
  clock: Clock = Clock.systemDefaultZone(),
) {
  Card(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val title = stringResource(card.type.title)
      Text(
        card.instance.label?.let { stringResource(R.string.card_title_labelled, title, it) }
          ?: title,
        style = MaterialTheme.typography.titleMedium,
      )
      when (val state = card.state) {
        CardState.Loading -> Note(R.string.card_loading)
        is CardState.Unavailable ->
          Notice(card.type.noticeText(state.notice), state.notice, onAction)
        is CardState.Ready -> {
          state.notice?.let { Notice(card.type.noticeText(it), it, onAction) }
          card.type.Content(state.data, card.instance.size, onAction)
          state.updatedAt?.let { UpdatedAt(it, clock) }
        }
      }
      editing?.invoke()
    }
  }
}

@Composable
private fun Note(@StringRes text: Int) {
  Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Notice(@StringRes text: Int, notice: CardNotice, onAction: (CardAction) -> Unit) {
  Note(text)
  if (notice.retryable) {
    TextButton(onClick = { onAction(CardAction.Refresh) }) {
      Text(stringResource(R.string.card_retry))
    }
  }
}

/** "Updated 5 minutes ago", in amber once it's [STALE_AFTER] old. */
@Composable
fun UpdatedAt(updatedAt: Instant, clock: Clock) {
  val stale = Duration.between(updatedAt, clock.instant()) > STALE_AFTER
  val amber = if (isSystemInDarkTheme()) AMBER_DARK else AMBER_LIGHT
  Text(
    stringResource(
      R.string.card_updated,
      DateUtils.getRelativeTimeSpanString(
        updatedAt.toEpochMilli(),
        clock.millis(),
        DateUtils.MINUTE_IN_MILLIS,
      ),
    ),
    style = MaterialTheme.typography.bodySmall,
    color = if (stale) amber else Color.Unspecified,
  )
}
