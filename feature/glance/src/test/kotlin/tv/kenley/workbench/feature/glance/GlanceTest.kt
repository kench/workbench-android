package tv.kenley.workbench.feature.glance

import android.content.Intent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardAction
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.card.CardTypeId
import tv.kenley.workbench.core.card.DashboardLayout
import tv.kenley.workbench.core.card.PlacedCard
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class GlanceTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()
  @get:Rule(order = 2) val folder = TemporaryFolder()

  private val auth = FakeAuth()
  private val type = NameCard()

  private fun card(id: String, pinned: Boolean, typeId: String = "test.name") =
    CardInstance(id, typeId, mapOf("name" to id), CardSize.Large, pinned)

  @Test
  fun showsOnlyPinnedCards_andRefreshesThemOnSignIn() = runTest {
    val layout =
      DashboardLayout(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
          File(folder.root, "test.preferences_pb")
        },
      )
    layout.edit(emptyList()) {
      listOf(card("a", pinned = true), card("b", pinned = false), card("c", true, "gone.card"))
    }
    val viewModel = GlanceViewModel(setOf(type), layout, auth)

    val cards = viewModel.state.first { it.cards != null }.cards.orEmpty()
    assertEquals(listOf("a"), cards.map { it.instance.instanceId })

    auth.state.value = AuthState.SignedIn(Account("person-1", "Kenley"))
    viewModel.state.first { type.refreshes.isNotEmpty() }
    assertEquals(listOf("a"), type.refreshes)
  }

  @Test
  fun screen_showsCardsSmall_andSaysToUnfoldAfterOpening() {
    val opened = mutableListOf<NavKey>()
    val placed = PlacedCard(card("a", pinned = true), type, CardState.Ready("a", null))
    composeTestRule.setContent { GlanceScreen(GlanceState(listOf(placed)), { opened += it }) }

    composeTestRule.onNodeWithText("a (Small)").assertExists()
    composeTestRule.onNodeWithText("Unfold your phone to see it.").assertDoesNotExist()
    composeTestRule.onNodeWithText("Open").performClick()

    assertEquals(listOf<NavKey>(OpenedKey), opened)
    composeTestRule.onNodeWithText("Unfold your phone to see it.").assertExists()
  }

  @Test
  @Config(qualifiers = "w469dp-h474dp")
  fun route_showsTheViewModelsCards_inTwoColumnsOnTheCoverScreen() = runTest {
    val layout =
      DashboardLayout(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
          File(folder.root, "test.preferences_pb")
        },
      )
    layout.edit(emptyList()) { listOf(card("a", pinned = true), card("b", pinned = true)) }
    val viewModel = GlanceViewModel(setOf(type), layout, auth)
    composeTestRule.setContent { GlanceRoute(onOpen = {}, viewModel = viewModel) }

    composeTestRule.waitUntil(5_000) {
      composeTestRule.onAllNodesWithText("b (Small)").fetchSemanticsNodes().isNotEmpty()
    }
    val a = composeTestRule.onNodeWithText("a (Small)").fetchSemanticsNode().boundsInRoot
    val b = composeTestRule.onNodeWithText("b (Small)").fetchSemanticsNode().boundsInRoot
    assertEquals(a.top, b.top)
  }

  @Test
  fun screen_withNothingPinned_saysHow() {
    composeTestRule.setContent { GlanceScreen(GlanceState(emptyList()), {}) }

    composeTestRule.onNodeWithText("Pin cards from the dashboard to see them here.").assertExists()
  }

  @Test
  fun screen_beforeTheLayoutIsRead_isBlank() {
    composeTestRule.setContent { GlanceScreen(GlanceState(), {}) }

    composeTestRule.onNodeWithText("Pin cards", substring = true).assertDoesNotExist()
  }
}

private object OpenedKey : NavKey

private class NameCard : CardType<String> {
  override val id = CardTypeId("test.name")
  override val title = android.R.string.ok
  override val sizes = CardSize.entries.toSet()
  val refreshes = mutableListOf<String>()

  override fun templates() = flowOf(emptyList<CardTemplate>())

  override fun state(instance: CardInstance) =
    MutableStateFlow(CardState.Ready(instance.params["name"].orEmpty(), null))

  override suspend fun refresh(instance: CardInstance, force: Boolean) {
    refreshes += instance.instanceId
  }

  @Composable
  override fun Content(data: String, size: CardSize, onAction: (CardAction) -> Unit) {
    Text("$data ($size)")
    TextButton(onClick = { onAction(CardAction.Open(OpenedKey)) }) { Text("Open") }
  }
}

private class FakeAuth : AuthRepository {
  override val state = MutableStateFlow<AuthState>(AuthState.Loading)

  override suspend fun signInIntent(): Intent? = null

  override suspend fun completeSignIn(result: Intent?) = Unit

  override suspend fun signOut(): Intent? = null
}
