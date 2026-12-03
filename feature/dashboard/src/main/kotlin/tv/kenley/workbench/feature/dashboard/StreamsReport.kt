package tv.kenley.workbench.feature.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import java.time.Clock
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.HeliosStream
import tv.kenley.workbench.core.network.StreamSource

/**
 * Each of a device's streams: state, source, where it goes and how it's doing (LLD 3, section 3),
 * with Start or Stop when [onChange] is given. Stop asks first: viewers lose the stream.
 */
@Composable
internal fun StreamsReport(
  report: DeviceStreams,
  clock: Clock,
  change: StreamChange = StreamChange(),
  onChange: ((streamId: String, live: Boolean) -> Unit)? = null,
) {
  change.error?.let { Message(it.text()) }
  if (report.streams.isEmpty()) {
    Message(R.string.streams_empty)
    return
  }
  var confirmStop by rememberSaveable { mutableStateOf<String?>(null) }
  for (stream in report.streams) {
    Column {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(stream.id, style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(stream.stateText()), style = MaterialTheme.typography.labelLarge)
      }
      if (onChange != null) {
        ChangeButton(stream, change) {
          if (stream.wantedLive) confirmStop = stream.id else onChange(stream.id, true)
        }
      }
      StreamDetails(stream, clock)
    }
  }
  confirmStop?.let { streamId ->
    ConfirmStop(
      streamId,
      onStop = {
        confirmStop = null
        onChange?.invoke(streamId, false)
      },
      onDismiss = { confirmStop = null },
    )
  }
}

/** What the stream reported, a line each. */
@Composable
private fun StreamDetails(stream: HeliosStream, clock: Clock) {
  stream.since?.let { Detail(stringResource(R.string.stream_since, relativeTime(it, clock))) }
  if (stream.wantedLive != (stream.state == HeliosStream.State.Live)) {
    Detail(
      stringResource(
        if (stream.wantedLive) R.string.stream_wanted_live else R.string.stream_wanted_stopped,
      ),
    )
  }
  stream.source?.let { Detail(sourceText(it)) }
  val profile = stream.profile
  val destination = stream.destination
  if (profile != null && destination != null) {
    Detail(stringResource(R.string.stream_route, profile, destination))
  }
  figures(stream)?.let { Detail(it) }
  stream.recording?.recordingText()?.let { Detail(stringResource(it)) }
  stream.lastError?.let { Detail(stringResource(R.string.stream_error, it)) }
}

@Composable
private fun ChangeButton(stream: HeliosStream, change: StreamChange, onClick: () -> Unit) {
  val label =
    when {
      change.streamId == stream.id && stream.wantedLive -> R.string.stream_action_stopping
      change.streamId == stream.id -> R.string.stream_action_starting
      stream.wantedLive -> R.string.stream_action_stop
      else -> R.string.stream_action_start
    }
  OutlinedButton(onClick = onClick, enabled = change.streamId == null) {
    Text(stringResource(label))
  }
}

@Composable
private fun ConfirmStop(streamId: String, onStop: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.stream_stop_title, streamId)) },
    text = { Text(stringResource(R.string.stream_stop_text)) },
    confirmButton = {
      TextButton(onClick = onStop) { Text(stringResource(R.string.stream_action_stop)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.stream_stop_cancel)) }
    },
  )
}

@StringRes
private fun StreamChangeError.text(): Int =
  when (this) {
    StreamChangeError.SignInAgain -> R.string.stream_change_sign_in
    StreamChangeError.Refused -> R.string.stream_change_refused
    StreamChangeError.Offline -> R.string.stream_change_offline
    StreamChangeError.Failed -> R.string.stream_change_failed
  }

@StringRes
internal fun HeliosStream.stateText(): Int =
  when (state) {
    null -> R.string.stream_not_reported
    HeliosStream.State.Stopped -> R.string.stream_stopped
    HeliosStream.State.WaitingForInput -> R.string.stream_waiting
    HeliosStream.State.Starting -> R.string.stream_starting
    HeliosStream.State.Live -> R.string.stream_live
    HeliosStream.State.Reconnecting -> R.string.stream_reconnecting
    HeliosStream.State.Failed -> R.string.stream_failed
    HeliosStream.State.Unknown -> R.string.stream_other
  }

@Composable
private fun sourceText(source: StreamSource): String =
  when (source) {
    is StreamSource.Camera -> stringResource(R.string.stream_source_camera, source.video)
    is StreamSource.Rtmp -> stringResource(R.string.stream_source_rtmp, source.key)
    is StreamSource.Test ->
      source.size?.let { stringResource(R.string.stream_source_test_size, it) }
        ?: stringResource(R.string.stream_source_test)
    StreamSource.Unknown -> stringResource(R.string.stream_source_other)
  }

/** "3000 kbps · 29.97 fps · 2 links", from whichever the device reported. */
@Composable
private fun figures(stream: HeliosStream): String? {
  val parts =
    listOfNotNull(
      stream.bitrateKbps?.let { stringResource(R.string.stream_bitrate, it) },
      stream.fps?.let { stringResource(R.string.stream_fps, it) },
      stream.activeLinks?.let { pluralStringResource(R.plurals.stream_links, it, it) },
    )
  return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** Only what's worth a line: nothing while recording is off or waiting. */
@StringRes
private fun HeliosStream.Recording.recordingText(): Int? =
  when (this) {
    HeliosStream.Recording.Off,
    HeliosStream.Recording.Idle -> null
    HeliosStream.Recording.Recording -> R.string.stream_recording
    HeliosStream.Recording.Unavailable -> R.string.stream_recording_unavailable
    HeliosStream.Recording.DiskFull -> R.string.stream_recording_disk_full
    HeliosStream.Recording.Error -> R.string.stream_recording_error
    HeliosStream.Recording.Unknown -> R.string.stream_recording_other
  }
