package tv.kenley.workbench.feature.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tv.kenley.workbench.core.network.HeliosDevice

/** The Helios devices card (Workbench LLD 3, section 2): who's online, at a glance. */
@Composable
fun DevicesCard(state: DevicesCardState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
  Card(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(stringResource(R.string.devices_title), style = MaterialTheme.typography.titleMedium)
      when (state) {
        DevicesCardState.Loading -> Message(R.string.devices_loading)
        DevicesCardState.NotSignedIn -> Message(R.string.devices_not_signed_in)
        DevicesCardState.NotConfigured -> Message(R.string.devices_not_configured)
        is DevicesCardState.Failed -> {
          Message(if (state.offline) R.string.devices_offline else R.string.devices_failed)
          TextButton(onClick = onRetry) { Text(stringResource(R.string.devices_retry)) }
        }
        is DevicesCardState.Devices -> DeviceList(state)
      }
    }
  }
}

@Composable
private fun Message(@StringRes text: Int) {
  Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun DeviceList(state: DevicesCardState.Devices) {
  if (state.devices.isEmpty()) {
    Message(R.string.devices_empty)
    return
  }
  Text(
    pluralStringResource(
      R.plurals.devices_summary,
      state.devices.size,
      state.online,
      state.devices.size,
    ),
    style = MaterialTheme.typography.bodyLarge,
  )
  for (device in state.devices) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Column {
        Text(device.thingName, style = MaterialTheme.typography.bodyMedium)
        Text(
          stringResource(
            when (device.role) {
              HeliosDevice.Role.Scanner -> R.string.device_role_scanner
              HeliosDevice.Role.Transcoder -> R.string.device_role_transcoder
              HeliosDevice.Role.Unknown -> R.string.device_role_unknown
            },
          ),
          style = MaterialTheme.typography.bodySmall,
        )
      }
      Text(stringResource(device.statusText()), style = MaterialTheme.typography.labelLarge)
    }
  }
}

@StringRes
private fun HeliosDevice.statusText(): Int =
  when {
    !enabled -> R.string.device_disabled
    connected == true -> R.string.device_online
    connected == false -> R.string.device_offline
    else -> R.string.device_unknown
  }
