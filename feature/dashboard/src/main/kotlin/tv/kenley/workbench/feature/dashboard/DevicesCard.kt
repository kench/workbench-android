package tv.kenley.workbench.feature.dashboard

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.Clock
import java.time.Instant
import tv.kenley.workbench.core.network.HeliosDevice

/** The Helios devices card (Workbench LLD 3, section 2): who's online, at a glance. */
@Composable
fun DevicesCard(
  state: DevicesCardState,
  onRetry: () -> Unit,
  onOpenDevice: (String) -> Unit,
  modifier: Modifier = Modifier,
  clock: Clock = Clock.systemDefaultZone(),
) {
  Card(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(stringResource(R.string.devices_title), style = MaterialTheme.typography.titleMedium)
      if (state.devices == null && state.refreshing) Message(R.string.devices_loading)
      state.notice?.let { notice ->
        Message(notice.text())
        if (notice.retryable) {
          TextButton(onClick = onRetry) { Text(stringResource(R.string.devices_retry)) }
        }
      }
      state.devices?.let { DeviceList(it, state.online, onOpenDevice) }
      when {
        state.devices != null && state.refreshing -> Message(R.string.devices_refreshing)
        state.updatedAt != null -> UpdatedAt(state.updatedAt, clock)
      }
    }
  }
}

/** "Updated 5 minutes ago". */
@Composable
internal fun UpdatedAt(updatedAt: Instant, clock: Clock) {
  Text(
    stringResource(
      R.string.devices_updated,
      DateUtils.getRelativeTimeSpanString(
        updatedAt.toEpochMilli(),
        clock.millis(),
        DateUtils.MINUTE_IN_MILLIS,
      ),
    ),
    style = MaterialTheme.typography.bodySmall,
  )
}

@StringRes
internal fun DevicesCardState.Notice.text(): Int =
  when (this) {
    DevicesCardState.Notice.NotSignedIn -> R.string.devices_not_signed_in
    DevicesCardState.Notice.SessionExpired -> R.string.devices_session_expired
    DevicesCardState.Notice.NotConfigured -> R.string.devices_not_configured
    DevicesCardState.Notice.Offline -> R.string.devices_offline
    DevicesCardState.Notice.Failed -> R.string.devices_failed
  }

@Composable
internal fun Message(@StringRes text: Int) {
  Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun DeviceList(devices: List<HeliosDevice>, online: Int, onOpen: (String) -> Unit) {
  if (devices.isEmpty()) {
    Message(R.string.devices_empty)
    return
  }
  Text(
    pluralStringResource(
      R.plurals.devices_summary,
      devices.size,
      online,
      devices.size,
    ),
    style = MaterialTheme.typography.bodyLarge,
  )
  for (device in devices) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable(role = Role.Button, onClick = { onOpen(device.id) })
          .padding(vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(device.thingName, style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(device.role.text()), style = MaterialTheme.typography.bodySmall)
      }
      Text(stringResource(device.statusText()), style = MaterialTheme.typography.labelLarge)
    }
  }
}

@StringRes
internal fun HeliosDevice.Role.text(): Int =
  when (this) {
    HeliosDevice.Role.Scanner -> R.string.device_role_scanner
    HeliosDevice.Role.Transcoder -> R.string.device_role_transcoder
    HeliosDevice.Role.Unknown -> R.string.device_role_unknown
  }

@StringRes
internal fun HeliosDevice.statusText(): Int =
  when {
    !enabled -> R.string.device_disabled
    connected == true -> R.string.device_online
    connected == false -> R.string.device_offline
    else -> R.string.device_unknown
  }
