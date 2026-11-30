package tv.kenley.workbench.feature.toolsample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.kenley.workbench.core.ui.WorkbenchScreen

/** The counter tool's screen, wired to its ViewModel. */
@Composable
fun CounterRoute(modifier: Modifier = Modifier, viewModel: CounterViewModel = hiltViewModel()) {
  val count by viewModel.count.collectAsStateWithLifecycle()
  CounterScreen(
    count = count,
    onIncrement = viewModel::increment,
    onDecrement = viewModel::decrement,
    onReset = viewModel::reset,
    modifier = modifier,
  )
}

/** Shows [count] with buttons to change it. Every action is a button, for D-pad and pointer use. */
@Composable
fun CounterScreen(
  count: Int,
  onIncrement: () -> Unit,
  onDecrement: () -> Unit,
  onReset: () -> Unit,
  modifier: Modifier = Modifier,
) {
  WorkbenchScreen(title = stringResource(R.string.tool_sample_counter_title), modifier = modifier) {
    Text(text = count.toString(), style = MaterialTheme.typography.displayLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilledTonalButton(onClick = onDecrement) {
        Text(stringResource(R.string.tool_sample_counter_decrement))
      }
      FilledTonalButton(onClick = onIncrement) {
        Text(stringResource(R.string.tool_sample_counter_increment))
      }
      OutlinedButton(onClick = onReset) { Text(stringResource(R.string.tool_sample_counter_reset)) }
    }
  }
}
