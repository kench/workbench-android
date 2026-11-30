package tv.kenley.workbench.feature.toolsample

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

@HiltViewModel
class CounterViewModel @Inject constructor(private val repository: CounterRepository) :
  ViewModel() {
  val count: StateFlow<Int> =
    repository.count.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = 0,
    )

  fun increment() {
    viewModelScope.launch { repository.add(1) }
  }

  fun decrement() {
    viewModelScope.launch { repository.add(-1) }
  }

  fun reset() {
    viewModelScope.launch { repository.reset() }
  }
}
