package tv.kenley.workbench.core.local

import kotlinx.coroutines.flow.Flow

/** Finds Helios boards on the current network. */
interface BoardDiscovery {
  /**
   * The boards found so far, by name. Searches while collected and stops when collection does.
   * Emits [BoardSearch.Failed] when the search can't run, for example without the local network
   * permission.
   */
  val boards: Flow<BoardSearch>
}

sealed interface BoardSearch {
  data class Found(val boards: List<LocalBoard>) : BoardSearch

  data object Failed : BoardSearch
}

/** The boards found so far, as services come and go. Not thread-safe: use from one coroutine. */
internal class BoardTable {
  private val boards = mutableMapOf<String, LocalBoard>()

  /** Adds or replaces the board behind [instanceName]. */
  fun found(instanceName: String, board: LocalBoard): BoardSearch.Found {
    boards[instanceName] = board
    return current()
  }

  fun lost(instanceName: String): BoardSearch.Found {
    boards.remove(instanceName)
    return current()
  }

  fun current() = BoardSearch.Found(boards.values.sortedBy { it.name })
}
