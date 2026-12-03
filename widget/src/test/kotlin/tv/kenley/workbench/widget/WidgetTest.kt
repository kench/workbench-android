package tv.kenley.workbench.widget

import android.content.Context
import android.content.res.Resources
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.card.CardAction
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardNotice
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.card.CardTypeId
import tv.kenley.workbench.core.card.PlacedCard

@RunWith(AndroidJUnit4::class)
class WidgetTest {
  @get:Rule val composeTestRule = createComposeRule()

  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val type = LinesCard(setOf(CardSize.Small, CardSize.Medium))
  private val card = CardInstance("w", "test.lines", size = CardSize.Small, label = "pocket")

  @Test
  fun model_showsTheCardsLinesOrWhyNot() {
    val updated = Instant.parse("2026-12-03T05:00:00Z")
    val title = "${context.getString(android.R.string.ok)} · pocket"

    assertEquals(
      WidgetModel(title, listOf("Small"), listOf("Medium"), updated),
      widgetModel(PlacedCard(card, type, CardState.Ready("x", updated)), context.resources),
    )
    assertEquals(
      listOf("The service didn't answer as expected.", "Medium"),
      widgetModel(
          PlacedCard(card, type, CardState.Ready("x", null, CardNotice.Failed)),
          context.resources,
        )
        .medium,
    )
    assertEquals(
      message(title, "Loading…"),
      widgetModel(PlacedCard(card, type, CardState.Loading), context.resources),
    )
    assertEquals(
      message(title, "Sign in from Settings to see this."),
      widgetModel(
        PlacedCard(card, type, CardState.Unavailable(CardNotice.NotSignedIn)),
        context.resources,
      ),
    )
    // A card without a medium size uses its smallest for both.
    val small = LinesCard(setOf(CardSize.Small))
    assertEquals(
      listOf("Small"),
      widgetModel(PlacedCard(card, small, CardState.Ready("x", null)), context.resources).medium,
    )
  }

  @Test
  fun models_sayWhenThereIsNoCard() = runTest {
    val types = mapOf("test.lines" to type)
    type.state.value = CardState.Ready("x", null)

    assertEquals(
      listOf("Touch and hold to pick a card."),
      models(null, types, context).first().small,
    )
    assertEquals(
      listOf("This card isn't in Workbench any more."),
      models(card.copy(typeId = "gone.card"), types, context).first().small,
    )
    assertEquals(listOf("Medium"), models(card, types, context).first().medium)
  }

  @Test
  fun widgets_knowTheirCards() {
    val json = Json.encodeToString(CardInstance.serializer(), card)

    assertEquals(card, CardWidget().card(preferencesOf(CARD_KEY to json)))
    assertNull(CardWidget().card(preferencesOf()))
    assertNull(CardWidget().card(mutablePreferencesOf(CARD_KEY to "not json")))
    assertEquals("helios.devices-overview", OverviewWidget().card(preferencesOf()).typeId)
  }

  @Test
  fun content_showsSmallOrMediumLinesByWidth() = runGlanceAppWidgetUnitTest {
    val model =
      WidgetModel("Title", listOf("Small"), listOf("Medium"), Instant.parse("2026-12-03T05:00:00Z"))
    setContext(context)
    setAppWidgetSize(DpSize(110.dp, 40.dp))
    provideComposable { WidgetContent(model) }

    onNode(hasText("Title")).assertExists()
    onNode(hasText("Small")).assertExists()
    onNode(hasText("Updated")).assertExists()
  }

  @Test
  fun content_mediumWidth() = runGlanceAppWidgetUnitTest {
    setContext(context)
    setAppWidgetSize(DpSize(250.dp, 110.dp))
    provideComposable { WidgetContent(message("Title", "Medium")) }

    onNode(hasText("Medium")).assertExists()
  }

  @Test
  fun choices_listEveryTypesTemplates() = runTest {
    assertEquals(emptyList<WidgetChoice>(), widgetChoices(emptyList()).first())
    assertEquals(
      listOf(WidgetChoice(CardTemplate(type.id, label = "pocket"), type.title)),
      widgetChoices(listOf(type)).first(),
    )
  }

  @Test
  fun picker_choosesACard() {
    val chosen = mutableListOf<WidgetChoice>()
    val choice = WidgetChoice(CardTemplate(type.id, label = "pocket"), type.title)
    composeTestRule.setContent { CardPicker(listOf(choice)) { chosen += it } }

    composeTestRule.onNodeWithText("Pick a card").assertExists()
    composeTestRule.onNodeWithText("pocket", substring = true).performClick()

    assertEquals(listOf(choice), chosen)
  }

  @Test
  fun picker_withNothingToPick_saysWhy() {
    composeTestRule.setContent { CardPicker(emptyList()) {} }

    composeTestRule
      .onNodeWithText("No cards to show yet. Sign in to Workbench first.")
      .assertExists()
  }

  @Test
  fun updater_redrawsWithoutWidgets() = runTest {
    WidgetUpdater(context).cacheChanged()
  }
}

/** Says which size it was drawn at. */
class LinesCard(
  override val sizes: Set<CardSize> = setOf(CardSize.Small, CardSize.Medium),
) : CardType<String> {
  override val id = CardTypeId("test.lines")
  override val title = android.R.string.ok
  val state = MutableStateFlow<CardState<String>>(CardState.Loading)

  override fun templates() = flowOf(listOf(CardTemplate(id, label = "pocket")))

  override fun state(instance: CardInstance) = state

  override suspend fun refresh(instance: CardInstance, force: Boolean) = Unit

  override fun widgetLines(data: String, size: CardSize, resources: Resources) = listOf(size.name)

  @Composable
  override fun Content(data: String, size: CardSize, onAction: (CardAction) -> Unit) {
    Text(data)
  }
}
