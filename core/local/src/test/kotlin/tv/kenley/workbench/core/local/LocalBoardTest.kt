package tv.kenley.workbench.core.local

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalBoardTest {
  private val address = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 5, 31))

  @Test
  fun boardHostname_readsTheAvahiInstanceName() {
    assertEquals("helios-pocket", boardHostname("Helios console on helios-pocket"))
    assertEquals("helios-back-pack", boardHostname("Helios console on helios-back-pack"))
    // Avahi's suffix for a second instance with the same name.
    assertEquals("helios-pocket", boardHostname("Helios console on helios-pocket #2"))
  }

  @Test
  fun boardHostname_ignoresOtherServices() {
    for (name in
      listOf(
        "Printer on office",
        "Helios console on printer",
        "Helios console on helios-",
        "Helios console on helios-Pocket",
        "helios-pocket",
      )) {
      assertNull(name, boardHostname(name))
    }
  }

  @Test
  fun localBoard_namesTheBoardAndItsMdnsHost() {
    assertEquals(
      LocalBoard("pocket", "helios-pocket.local", 8080, listOf(address)),
      localBoard("helios-pocket", 8080, listOf(address)),
    )
  }

  @Test
  fun boardTable_tracksServicesAsTheyComeAndGo() {
    val table = BoardTable()
    val pocket = localBoard("helios-pocket", 8080, listOf(address))
    val backpack = localBoard("helios-backpack", 8080, emptyList())

    assertEquals(BoardSearch.Found(emptyList()), table.current())
    // Finding nothing yet isn't a failed search.
    assertNotEquals(BoardSearch.Failed, table.current())
    table.found("Helios console on helios-pocket", pocket)
    assertEquals(
      BoardSearch.Found(listOf(backpack, pocket)),
      table.found("Helios console on helios-backpack", backpack),
    )
    // A new address for the same service replaces it.
    val moved = pocket.copy(addresses = emptyList())
    assertEquals(
      BoardSearch.Found(listOf(backpack, moved)),
      table.found("Helios console on helios-pocket", moved),
    )
    assertEquals(
      BoardSearch.Found(listOf(moved)),
      table.lost("Helios console on helios-backpack"),
    )
  }
}
