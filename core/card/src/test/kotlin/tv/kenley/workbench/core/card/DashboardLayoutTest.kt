package tv.kenley.workbench.core.card

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DashboardLayoutTest {
  @get:Rule val folder = TemporaryFolder()

  private val a = card("a")
  private val b = card("b")
  private val c = card("c")

  @Test
  fun startsUnsaved_thenKeepsEdits() = runTest {
    val layout = DashboardLayout(testDataStore(folder, backgroundScope))
    assertNull(layout.cards.first())

    layout.edit(defaults = listOf(a)) { it.adding(b) }
    assertEquals(listOf(a, b), layout.cards.first())

    // Defaults apply only before the first save.
    layout.edit(defaults = listOf(c)) { it.removing("a") }
    assertEquals(listOf(b), layout.cards.first())
  }

  @Test
  fun unreadableLayout_readsAsUnsaved() = runTest {
    val store = testDataStore(folder, backgroundScope)
    val layout = DashboardLayout(store)

    store.edit { it[stringPreferencesKey("dashboard.layout")] = "not json" }
    assertNull(layout.cards.first())
    store.edit { it[stringPreferencesKey("dashboard.layout")] = """[{"instanceId": "x"}]""" }
    assertNull(layout.cards.first())
    store.edit {
      it[stringPreferencesKey("dashboard.layout")] =
        """[{"instanceId": "x", "typeId": "t.a", "size": "Huge"}]"""
    }
    assertNull(layout.cards.first())

    // A field from a newer version is ignored.
    store.edit {
      it[stringPreferencesKey("dashboard.layout")] =
        """[{"instanceId": "x", "typeId": "t.a", "size": "Small", "colour": "red"}]"""
    }
    assertEquals(listOf(CardInstance("x", "t.a", size = CardSize.Small)), layout.cards.first())
  }

  @Test
  fun moving_staysAmongVisibleCardsAndClamps() {
    val hidden = card("h", typeId = "gone.card")
    val cards = listOf(a, hidden, b, c)
    val visible = { card: CardInstance -> card.typeId != "gone.card" }

    assertEquals(listOf(b, hidden, a, c), cards.moving("a", 1, visible))
    assertEquals(listOf(a, hidden, c, b), cards.moving("c", -1, visible))
    assertEquals(listOf(c, hidden, a, b), cards.moving("c", -5, visible))
    assertEquals(cards, cards.moving("c", 1, visible))
    assertEquals(cards, cards.moving("nope", 1, visible))
    assertEquals(listOf(hidden, a, b, c), cards.moving("a", 1))
  }

  @Test
  fun changing_onlyTheCardNamed() {
    val cards = listOf(a, b)

    assertEquals(
      listOf(a, b.copy(pinnedToGlance = true)),
      cards.changing("b") { it.copy(pinnedToGlance = true) },
    )
  }
}
