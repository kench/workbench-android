package tv.kenley.workbench.core.local

import java.net.InetAddress
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RememberingDiscoveryTest {
  @Test
  fun foundBoards_areRemembered() = runTest {
    val board =
      LocalBoard("pocket", "helios-pocket.local", 8080, listOf(InetAddress.getLoopbackAddress()))
    val known = KnownBoards()
    val inner =
      object : BoardDiscovery {
        override val boards = flowOf(BoardSearch.Failed, BoardSearch.Found(listOf(board)))
      }

    val seen = RememberingDiscovery(inner, known).boards.toList()

    assertEquals(listOf(BoardSearch.Failed, BoardSearch.Found(listOf(board))), seen)
    assertEquals(board, known.byHost("helios-pocket.local"))
  }
}
