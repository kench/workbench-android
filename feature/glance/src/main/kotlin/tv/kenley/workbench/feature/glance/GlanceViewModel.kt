package tv.kenley.workbench.feature.glance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.card.DashboardLayout
import tv.kenley.workbench.core.card.PlacedCard
import tv.kenley.workbench.core.card.placedCards

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** What the glance screen shows: the pinned cards, or null until the layout has been read. */
data class GlanceState(val cards: List<PlacedCard<*>>? = null)

/** The cards pinned to the glance screen, in dashboard order (Workbench LLD 3, section 5). */
@HiltViewModel
class GlanceViewModel
@Inject
constructor(
  types: Set<@JvmSuppressWildcards CardType<*>>,
  layout: DashboardLayout,
  auth: AuthRepository,
) : ViewModel() {
  private val types = types.associateBy { it.id.value }
  private val pinned = layout.cards.map { cards -> cards.orEmpty().filter { it.pinnedToGlance } }

  val state: StateFlow<GlanceState> =
    placedCards(this.types, pinned)
      .map { GlanceState(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), GlanceState())

  init {
    // Refresh old data whenever someone signs in or the screen opens, as the dashboard does.
    viewModelScope.launch {
      auth.state
        .map { (it as? AuthState.SignedIn)?.account?.subject }
        .distinctUntilChanged()
        .filterNotNull()
        .collect {
          pinned.first().forEach { card ->
            launch { this@GlanceViewModel.types[card.typeId]?.refresh(card, force = false) }
          }
        }
    }
  }
}
