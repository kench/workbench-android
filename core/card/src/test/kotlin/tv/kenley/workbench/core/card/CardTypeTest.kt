package tv.kenley.workbench.core.card

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTypeTest {
  @Test
  fun typeIds_areDottedLowerCase() {
    assertEquals("helios.devices-overview", CardTypeId("helios.devices-overview").toString())
    assertThrows(IllegalArgumentException::class.java) { CardTypeId("Helios") }
    assertThrows(IllegalArgumentException::class.java) { CardTypeId("helios") }
  }

  @Test
  fun onlyConnectionProblems_canBeRetried() {
    assertEquals(
      setOf(CardNotice.Offline, CardNotice.Failed),
      CardNotice.entries.filter { it.retryable }.toSet(),
    )
  }

  @Test
  fun newCards_getMediumWhereTheyCan() {
    assertEquals(CardSize.Medium, defaultSize(TextCard()))
    assertEquals(CardSize.Small, defaultSize(TextCard(setOf(CardSize.Small, CardSize.Large))))
    assertEquals(CardSize.Large, defaultSize(TextCard(setOf(CardSize.Large))))
  }

  @Test
  fun newCards_takeTheTemplatesTypeAndParams() {
    val template =
      CardTemplate(CardTypeId("helios.device-status"), mapOf("deviceId" to "d-1"), "pocket")

    val first = CardInstance.of(template, CardSize.Small)
    val second = CardInstance.of(template, CardSize.Small)

    assertEquals("helios.device-status", first.typeId)
    assertEquals(mapOf("deviceId" to "d-1"), first.params)
    assertEquals("pocket", first.label)
    assertFalse(first.pinnedToGlance)
    assertNotEquals(first.instanceId, second.instanceId)
  }

  @Test
  fun glance_usesSmallWhereItCan() {
    assertEquals(CardSize.Small, glanceSize(TextCard()))
    assertEquals(CardSize.Medium, glanceSize(TextCard(setOf(CardSize.Medium, CardSize.Large))))
  }

  @Test
  fun placedCards_skipUnknownTypes() = runTest {
    val type = TextCard()
    type.state.value = CardState.Ready("hi", null)
    val types = mapOf(type.id.value to type)

    val placed = placedCards(types, flowOf(listOf(card("a"), card("b", typeId = "gone.card"))))

    assertEquals(listOf("a"), placed.first().map { it.instance.instanceId })
    assertEquals(emptyList<Any>(), placedCards(types, flowOf(emptyList())).first())
  }

  @Test
  fun placing_pairsTheCardWithItsState() = runTest {
    val type = TextCard()
    type.state.value = CardState.Ready("hi", null)
    val instance = card("a")

    val placed = type.place(instance).first()

    assertSame(type, placed.type)
    assertEquals(instance, placed.instance)
    assertEquals(CardState.Ready("hi", null), placed.state)
    assertTrue(placed.state is CardState.Ready)
  }
}
