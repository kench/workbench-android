package tv.kenley.workbench.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.card.DashboardLayout
import tv.kenley.workbench.core.card.PlacedCard
import tv.kenley.workbench.core.card.adding
import tv.kenley.workbench.core.card.changing
import tv.kenley.workbench.core.card.defaultSize
import tv.kenley.workbench.core.card.moving
import tv.kenley.workbench.core.card.place
import tv.kenley.workbench.core.card.removing

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The first card, before anyone edits the layout. Its ID is fixed so it stays the same card. */
internal val DEFAULT_LAYOUT =
  listOf(CardInstance("default-devices-overview", DEVICES_OVERVIEW.value, size = CardSize.Medium))

/** A card someone can add, and its type's title. */
data class AddableCard(val template: CardTemplate, val title: Int)

/**
 * What the dashboard shows (Workbench LLD 3, section 2.3).
 *
 * @property cards the placed cards of known types, in order.
 * @property addable the cards that can be added, while editing.
 */
data class DashboardState(
  val cards: List<PlacedCard<*>> = emptyList(),
  val editing: Boolean = false,
  val refreshing: Boolean = false,
  val addable: List<AddableCard> = emptyList(),
)

/** A change to the dashboard. */
sealed interface DashboardAction {
  data class Edit(val on: Boolean) : DashboardAction

  data class Add(val template: CardTemplate) : DashboardAction

  data class Remove(val instanceId: String) : DashboardAction

  /** Moves a card [by] places: -1 is up. */
  data class Move(val instanceId: String, val by: Int) : DashboardAction

  data class Resize(val instanceId: String, val size: CardSize) : DashboardAction

  data class Pin(val instanceId: String, val pinned: Boolean) : DashboardAction

  /** Refreshes every card, or just [instance]. */
  data class Refresh(val instance: CardInstance? = null) : DashboardAction
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel
@Inject
constructor(
  types: Set<@JvmSuppressWildcards CardType<*>>,
  private val layout: DashboardLayout,
  auth: AuthRepository,
) : ViewModel() {
  private val types = types.associateBy { it.id.value }
  private val editing = MutableStateFlow(false)
  private val refreshing = MutableStateFlow(false)
  private var refreshJob: Job? = null

  private val instances: Flow<List<CardInstance>> =
    layout.cards.map { it ?: DEFAULT_LAYOUT }.distinctUntilChanged()

  val state: StateFlow<DashboardState> =
    combine(placed(), editing, refreshing, addable()) { cards, editing, refreshing, addable ->
        DashboardState(cards, editing, refreshing, if (editing) addable else emptyList())
      }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardState(refreshing = true),
      )

  init {
    // The cache shows at once; refresh whenever someone signs in or the screen opens, unless the
    // data is fresh.
    viewModelScope.launch {
      auth.state
        .map { (it as? AuthState.SignedIn)?.account?.subject }
        .distinctUntilChanged()
        .filterNotNull()
        .collect { refresh(force = false) }
    }
  }

  fun onAction(action: DashboardAction) {
    when (action) {
      is DashboardAction.Edit -> editing.value = action.on
      is DashboardAction.Add -> add(action.template)
      is DashboardAction.Remove -> edit { it.removing(action.instanceId) }
      is DashboardAction.Move ->
        edit { cards -> cards.moving(action.instanceId, action.by) { it.typeId in types } }
      is DashboardAction.Resize ->
        edit { cards -> cards.changing(action.instanceId) { it.copy(size = action.size) } }
      is DashboardAction.Pin ->
        edit { cards ->
          cards.changing(action.instanceId) { it.copy(pinnedToGlance = action.pinned) }
        }
      is DashboardAction.Refresh ->
        action.instance?.let { refresh(listOf(it), force = true) } ?: refresh(force = true)
    }
  }

  private fun add(template: CardTemplate) {
    val type = types[template.typeId.value] ?: return
    val card = CardInstance.of(template, defaultSize(type))
    edit { it.adding(card) }
    refresh(listOf(card), force = false)
  }

  private fun edit(change: (List<CardInstance>) -> List<CardInstance>) {
    viewModelScope.launch { layout.edit(DEFAULT_LAYOUT, change) }
  }

  private fun refresh(force: Boolean) {
    viewModelScope.launch { refresh(instances.first(), force) }
  }

  /** Refreshes [cards] in parallel. A refresh of everything waits for one under way. */
  private fun refresh(cards: List<CardInstance>, force: Boolean) {
    if (refreshJob?.isActive == true) return
    refreshJob = viewModelScope.launch {
      refreshing.value = true
      try {
        cards
          .mapNotNull { card -> types[card.typeId]?.let { launch { it.refresh(card, force) } } }
          .joinAll()
      } finally {
        refreshing.value = false
      }
    }
  }

  private fun placed(): Flow<List<PlacedCard<*>>> = instances.flatMapLatest { cards ->
    val placed = cards.mapNotNull { card -> types[card.typeId]?.place(card) }
    if (placed.isEmpty()) flowOf(emptyList()) else combine(placed) { it.toList() }
  }

  /** While editing: every template of every type, less the cards already placed. */
  private fun addable(): Flow<List<AddableCard>> = editing.flatMapLatest { on ->
    val templates = types.values.map { type -> type.templates().map { type to it } }
    if (!on || templates.isEmpty()) {
      flowOf(emptyList())
    } else {
      combine(combine(templates) { it.toList() }, instances) { all, placed ->
        val taken = placed.map { it.typeId to it.params }.toSet()
        all.flatMap { (type, list) ->
          list
            .filter { (it.typeId.value to it.params) !in taken }
            .map { AddableCard(it, type.title) }
        }
      }
    }
  }
}
