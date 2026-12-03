package tv.kenley.workbench.feature.dashboard

import java.time.Instant
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardNotice
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.network.ApiError

/**
 * What of a cache a screen may show, so an error never hides the last known data (HLD 7.3).
 *
 * @property value the data, or null when there's nothing to show.
 * @property updatedAt when [value] was fetched.
 * @property notice what needs attention, if anything.
 */
data class CacheView<out T>(
  val value: T? = null,
  val updatedAt: Instant? = null,
  val notice: CardNotice? = null,
)

/**
 * The part of this cache the person signed in may see: only their own data, plus the last known
 * data after their session expires (LLD 2, section 3.4). A retry in progress hides the old error.
 */
internal fun <T : Any> Cached<T?>.visibleTo(auth: AuthState, refreshing: Boolean): CacheView<T> =
  when (auth) {
    AuthState.Loading -> CacheView()
    AuthState.NotConfigured -> CacheView(notice = CardNotice.NotConfigured)
    is AuthState.SignedOut ->
      if (auth.reason == AuthState.SignedOut.Reason.SessionExpired) {
        CacheView(value.takeIf { fetchedAt != null }, fetchedAt, CardNotice.SessionExpired)
      } else {
        CacheView(notice = CardNotice.NotSignedIn)
      }
    is AuthState.SignedIn -> {
      val mine = owner == auth.account.subject
      CacheView(
        value = value.takeIf { mine && fetchedAt != null },
        updatedAt = fetchedAt?.takeIf { mine },
        notice = lastError?.takeIf { mine }?.toNotice()?.takeUnless { refreshing && it.retryable },
      )
    }
  }

private fun ApiError.toNotice(): CardNotice =
  when (this) {
    ApiError.NotConfigured -> CardNotice.NotConfigured
    ApiError.NotSignedIn -> CardNotice.NotSignedIn
    ApiError.Offline -> CardNotice.Offline
    ApiError.BadResponse,
    is ApiError.Http -> CardNotice.Failed
  }

/** The card state for what may be shown: data if any, else why not, else still loading. */
internal fun <T> CacheView<T>.toCardState(): CardState<T> =
  when {
    value != null -> CardState.Ready(value, updatedAt, notice)
    notice != null -> CardState.Unavailable(notice)
    else -> CardState.Loading
  }
