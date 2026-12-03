package tv.kenley.workbench.core.card

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardFrameTest {
  @get:Rule val composeTestRule = createComposeRule()

  private val now = Instant.parse("2026-12-02T12:00:00Z")
  private val clock = Clock.fixed(now, ZoneOffset.UTC)
  private val type = TextCard()

  @Test
  fun showsEachState_andAsksForItsActions() {
    val actions = mutableListOf<CardAction>()
    var state by mutableStateOf<CardState<String>>(CardState.Loading)
    var editing by mutableStateOf(false)
    composeTestRule.setContent {
      CardFrame(
        PlacedCard(card("a", size = CardSize.Small), type, state),
        onAction = { actions += it },
        editing = if (editing) ({ Text("Edit controls") }) else null,
        clock = clock,
      )
    }

    composeTestRule.onNodeWithText("Loading…").assertExists()

    state = CardState.Unavailable(CardNotice.NotSignedIn)
    composeTestRule.onNodeWithText("Sign in from Settings to see this.").assertExists()
    composeTestRule.onNodeWithText("Retry").assertDoesNotExist()

    state = CardState.Unavailable(CardNotice.Offline)
    composeTestRule.onNodeWithText("Couldn't connect. Check your connection.").assertExists()
    composeTestRule.onNodeWithText("Retry").performClick()
    assertEquals(listOf<CardAction>(CardAction.Refresh), actions)

    state = CardState.Ready("hello", now.minus(Duration.ofMinutes(5)), CardNotice.Failed)
    composeTestRule.onNodeWithText("hello at Small").assertExists()
    composeTestRule.onNodeWithText("The service didn't answer as expected.").assertExists()
    composeTestRule.onNodeWithText("Updated 5 minutes ago").assertExists()
    composeTestRule.onNodeWithText("Open").performClick()
    assertEquals(CardAction.Open(OpenedKey), actions.last())

    editing = true
    state = CardState.Ready("old", now.minus(Duration.ofHours(2)))
    composeTestRule.onNodeWithText("Updated 2 hours ago").assertExists()
    composeTestRule.onNodeWithText("Edit controls").assertExists()
  }

  @Test
  fun atSize_drawsTheCardAtThatSize() {
    composeTestRule.setContent {
      PlacedCard(card("a", size = CardSize.Large), type, CardState.Ready("hi", null))
        .atSize(CardSize.Small)
        .Show(onAction = {})
    }

    composeTestRule.onNodeWithText("hi at Small").assertExists()
  }

  @Test
  fun defaultNoticeTexts_coverEveryNotice() {
    var notice by mutableStateOf(CardNotice.SessionExpired)
    composeTestRule.setContent {
      PlacedCard(card("a").copy(label = "pocket"), type, CardState.Unavailable(notice))
        .Show(onAction = {})
    }

    composeTestRule.onNodeWithText(" · pocket", substring = true).assertExists()

    composeTestRule
      .onNodeWithText("Your session ended. Sign in again from Settings to update this.")
      .assertExists()
    notice = CardNotice.NotConfigured
    composeTestRule.onNodeWithText("This isn't set up in this build yet.").assertExists()
  }
}
