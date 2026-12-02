package tv.kenley.workbench.feature.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import tv.kenley.workbench.core.local.BoardDiscovery
import tv.kenley.workbench.core.local.BoardSearch

/** Emits [search]; counts how many searches started. */
class FakeBoardDiscovery : BoardDiscovery {
  val search = MutableStateFlow<BoardSearch>(BoardSearch.Found(emptyList()))
  var started = 0

  override val boards: Flow<BoardSearch> = search.onStart { started++ }
}
