package tv.kenley.workbench.core.local

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach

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

/** Discovery that also tells [KnownBoards] where each board is, for connecting to it. */
internal class RememberingDiscovery(
  private val discovery: BoardDiscovery,
  private val known: KnownBoards,
) : BoardDiscovery {
  @Inject
  constructor(nsd: NsdBoardDiscovery, known: KnownBoards) : this(nsd as BoardDiscovery, known)

  override val boards: Flow<BoardSearch> =
    discovery.boards.onEach { if (it is BoardSearch.Found) known.remember(it.boards) }
}
