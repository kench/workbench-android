package tv.kenley.workbench.feature.dashboard

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardTypeId
import tv.kenley.workbench.core.card.DashboardLayout
import tv.kenley.workbench.core.testing.MainDispatcherRule

class DashboardViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()
  @get:Rule val folder = TemporaryFolder()

  private val auth = FakeAuthRepository(AuthState.Loading)
  private val overview = NamedCard(DEVICES_OVERVIEW.value)
  private val named = NamedCard("test.named", templates = MutableStateFlow(listOf("a", "b")))
  private lateinit var layout: DashboardLayout

  private fun TestScope.viewModel(): DashboardViewModel {
    layout = DashboardLayout(testDataStore(folder, backgroundScope))
    return DashboardViewModel(setOf(overview, named), layout, auth)
  }

  private fun DashboardState.names() = shown().map { it.first }

  private fun DashboardState.shown() = cards.map {
    (it.state as CardState.Ready<*>).data to it.instance.size
  }

  @Test
  fun startsWithTheOverview_andRefreshesOnSignIn() = runTest {
    val viewModel = viewModel()

    viewModel.state.test {
      val states = States(this)
      val first = states.until { it.cards.isNotEmpty() }
      assertEquals(listOf(DEVICES_OVERVIEW.value to CardSize.Medium), first.shown())
      assertEquals(emptyList<String>(), overview.refreshes)

      auth.state.value = signedIn
      states.until { overview.refreshes.isNotEmpty() && !it.refreshing }
      assertEquals(listOf("default-devices-overview:false"), overview.refreshes)
      // The same person again isn't a new sign-in.
      auth.state.value = signedIn.copy()
      viewModel.onAction(DashboardAction.Refresh())
      states.until { overview.refreshes.size == 2 && !it.refreshing }
      assertEquals(
        listOf("default-devices-overview:false", "default-devices-overview:true"),
        overview.refreshes,
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun editing_addsMovesResizesPinsAndRemoves() = runTest {
    val viewModel = viewModel()

    viewModel.state.test {
      val states = States(this)
      assertTrue(states.until { it.cards.isNotEmpty() }.addable.isEmpty())
      viewModel.onAction(DashboardAction.Edit(true))
      assertEquals(
        listOf("a", "b"),
        states.until { it.addable.isNotEmpty() }.addable.map { it.template.label },
      )

      viewModel.onAction(
        DashboardAction.Add(CardTemplate(CardTypeId("test.named"), mapOf("name" to "a"), "a")),
      )
      var state = states.until { it.cards.size == 2 && it.addable.size == 1 }
      assertEquals(listOf(DEVICES_OVERVIEW.value, "a"), state.names())
      assertEquals(listOf("b"), state.addable.map { it.template.label })
      val added = state.cards.last().instance
      states.until { !it.refreshing }
      assertEquals(listOf("${added.instanceId}:false"), named.refreshes)

      viewModel.onAction(DashboardAction.Move(added.instanceId, -1))
      viewModel.onAction(DashboardAction.Resize(added.instanceId, CardSize.Large))
      viewModel.onAction(DashboardAction.Pin(added.instanceId, true))
      state = states.until { it.cards.first().instance.pinnedToGlance }
      assertEquals(
        listOf("a" to CardSize.Large, DEVICES_OVERVIEW.value to CardSize.Medium),
        state.shown(),
      )

      viewModel.onAction(DashboardAction.Refresh(added))
      states.until { named.refreshes.size == 2 && !it.refreshing }
      assertEquals("${added.instanceId}:true", named.refreshes.last())
      viewModel.onAction(DashboardAction.Remove(added.instanceId))
      assertEquals(listOf(DEVICES_OVERVIEW.value), states.until { it.cards.size == 1 }.names())

      viewModel.onAction(DashboardAction.Edit(false))
      state = states.until { !it.editing }
      assertTrue(state.addable.isEmpty())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun cardsOfUnknownTypes_areHiddenButKept() = runTest {
    val viewModel = viewModel()
    val gone = CardInstance("gone", "removed.card", size = CardSize.Small)
    layout.edit(emptyList()) { listOf(gone) + DEFAULT_LAYOUT }

    viewModel.state.test {
      val states = States(this)
      assertEquals(listOf(DEVICES_OVERVIEW.value), states.until { it.cards.isNotEmpty() }.names())
      viewModel.onAction(DashboardAction.Add(CardTemplate(CardTypeId("removed.card"))))
      viewModel.onAction(DashboardAction.Remove("default-devices-overview"))
      states.until { it.cards.isEmpty() }
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(listOf(gone), layout.cards.first())
  }

  @Test
  fun refreshing_showsProgress_andDoesntOverlap() = runTest {
    auth.state.value = signedIn
    overview.gate = CompletableDeferred()
    val viewModel = viewModel()

    viewModel.state.test {
      val states = States(this)
      states.until { it.refreshing && overview.refreshes.isNotEmpty() }
      viewModel.onAction(DashboardAction.Refresh())
      overview.gate?.complete(Unit)
      states.until { !it.refreshing }
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(listOf("default-devices-overview:false"), overview.refreshes)
  }
}

/**
 * States as they come: the layout is read on another thread, so tests wait for what they expect.
 */
private class States(private val turbine: ReceiveTurbine<DashboardState>) {
  private var last: DashboardState? = null

  /** The latest state if [done] accepts it, else the next one it does. */
  suspend fun until(done: (DashboardState) -> Boolean): DashboardState {
    last?.takeIf(done)?.let {
      return it
    }
    while (true) {
      val state = turbine.awaitItem()
      last = state
      if (done(state)) return state
    }
  }
}
