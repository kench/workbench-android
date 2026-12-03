package tv.kenley.workbench.feature.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardNotice
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardTypeId
import tv.kenley.workbench.core.card.PlacedCard
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()

  private val type = NamedCard("test.named", sizes = setOf(CardSize.Small, CardSize.Medium))
  private val actions = mutableListOf<DashboardAction>()
  private val opened = mutableListOf<NavKey>()

  private fun placed(name: String, size: CardSize = CardSize.Medium, pinned: Boolean = false) =
    PlacedCard(
      CardInstance(name, "test.named", mapOf("name" to name), size, pinned),
      type,
      CardState.Ready(name, fetchedAt),
    )

  @Test
  fun showsCards_andEditsThem() {
    val a = placed("a")
    val b = placed("b", CardSize.Small, pinned = true)
    val addable = AddableCard(CardTemplate(CardTypeId("test.named"), label = "c"), type.title)
    var state by mutableStateOf(DashboardState(cards = listOf(a, b)))
    composeTestRule.setContent {
      DashboardScreen(state, onAction = { actions += it }, onOpen = { opened += it })
    }

    composeTestRule.onNodeWithText("a (Medium)").assertExists()
    composeTestRule.onNodeWithText("b (Small)").assertExists()
    composeTestRule.onNodeWithText("Up").assertDoesNotExist()
    composeTestRule.onNodeWithText("Refresh").performClick()
    composeTestRule.onNodeWithText("Edit").performClick()
    assertEquals(listOf(DashboardAction.Refresh(), DashboardAction.Edit(true)), actions)

    state = state.copy(editing = true, addable = listOf(addable))
    actions.clear()
    composeTestRule.onAllNodesWithText("Up")[0].assertIsNotEnabled()
    composeTestRule.onAllNodesWithText("Down")[1].assertIsNotEnabled()
    composeTestRule.onAllNodesWithText("Down")[0].performClick()
    composeTestRule.onAllNodesWithText("Up")[1].performScrollTo().performClick()
    composeTestRule.onNodeWithText("Size: medium").performClick()
    composeTestRule.onNodeWithText("Size: small").performScrollTo().performClick()
    composeTestRule.onNodeWithText("Pin to glance").performClick()
    composeTestRule.onNodeWithText("Unpin").performScrollTo().performClick()
    composeTestRule.onAllNodesWithText("Remove")[0].performScrollTo().performClick()
    assertEquals(
      listOf(
        DashboardAction.Move("a", 1),
        DashboardAction.Move("b", -1),
        DashboardAction.Resize("a", CardSize.Small),
        DashboardAction.Resize("b", CardSize.Medium),
        DashboardAction.Pin("a", true),
        DashboardAction.Pin("b", false),
        DashboardAction.Remove("a"),
      ),
      actions,
    )

    actions.clear()
    composeTestRule.onNodeWithText("Add a card").performScrollTo().performClick()
    composeTestRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
    composeTestRule.onNodeWithText("Add a card").performScrollTo().performClick()
    composeTestRule.onNodeWithText("Helios devices: c").performClick()
    assertEquals(listOf<DashboardAction>(DashboardAction.Add(addable.template)), actions)

    state = state.copy(editing = false, refreshing = true)
    composeTestRule.onNodeWithText("Updating…").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Done").assertDoesNotExist()
  }

  @Test
  fun withoutCards_saysHowToAddThem() {
    composeTestRule.setContent {
      DashboardScreen(DashboardState(editing = true), onAction = { actions += it }, onOpen = {})
    }

    composeTestRule.onNodeWithText("No cards. Tap Edit to add some.").assertExists()
    composeTestRule.onNodeWithText("Add a card").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Done").performClick()
    assertEquals(listOf<DashboardAction>(DashboardAction.Edit(false)), actions)
  }

  @Test
  fun cardActions_openOrRefresh() {
    val overview =
      DevicesOverviewCard(
        FakeAuthRepository(),
        FakeDeviceRepository(ApiResult.Success(emptyList())),
      )
    val card =
      PlacedCard(
        DEFAULT_LAYOUT.single(),
        overview,
        CardState.Ready(
          listOf(device("t-1")),
          fetchedAt,
          CardNotice.Offline,
        ),
      )
    composeTestRule.setContent {
      DashboardScreen(
        DashboardState(cards = listOf(card)),
        onAction = { actions += it },
        onOpen = { opened += it },
      )
    }

    composeTestRule.onNodeWithText("t-1").performClick()
    composeTestRule.onNodeWithText("Retry").performClick()

    assertEquals(listOf<NavKey>(DeviceDetailKey("d-t-1")), opened)
    assertEquals(listOf<DashboardAction>(DashboardAction.Refresh(card.instance)), actions)
  }
}
