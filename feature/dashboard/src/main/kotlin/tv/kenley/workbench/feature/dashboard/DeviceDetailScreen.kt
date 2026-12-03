package tv.kenley.workbench.feature.dashboard

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Clock
import java.time.Instant
import kotlin.math.roundToInt
import tv.kenley.workbench.core.card.UpdatedAt
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.GpsFix
import tv.kenley.workbench.core.ui.WorkbenchScreen

private const val MPS_TO_KMH = 3.6

/** The device detail screen for [key], wired to its [DeviceDetailViewModel]. */
@Composable
fun DeviceDetailRoute(
  key: DeviceDetailKey,
  modifier: Modifier = Modifier,
  viewModel: DeviceDetailViewModel =
    hiltViewModel<DeviceDetailViewModel, DeviceDetailViewModel.Factory>(
      key = key.deviceId,
      creationCallback = { it.create(key.deviceId) },
    ),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  DeviceDetailScreen(
    state = state,
    onRefresh = viewModel::reload,
    onChangeStream = viewModel::changeStream,
    modifier = modifier,
  )
}

/** One device's status, location and uplinks (LLD 3, section 3). */
@Composable
fun DeviceDetailScreen(
  state: DeviceDetailState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
  onChangeStream: (streamId: String, live: Boolean) -> Unit = { _, _ -> },
  clock: Clock = Clock.systemDefaultZone(),
) {
  WorkbenchScreen(title = state.device?.thingName ?: state.deviceId, modifier = modifier) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        state.device?.let { device ->
          Text(
            stringResource(
              R.string.detail_summary,
              stringResource(device.role.text()),
              stringResource(device.statusText()),
            ),
            style = MaterialTheme.typography.bodyLarge,
          )
        }
        if (state.canRefresh) {
          TextButton(onClick = onRefresh, enabled = !state.refreshing) {
            Text(
              stringResource(
                if (state.refreshing) R.string.devices_refreshing else R.string.detail_refresh,
              ),
            )
          }
        }
      }
      state.board?.let { Detail(stringResource(R.string.detail_from_board, it)) }
      // Sign-in and set-up notices are the same for both reports, so they're shown once.
      listOf(state.location.notice, state.uplinks.notice, state.streams.notice)
        .firstOrNull { it != null && !it.retryable }
        ?.let { Message(it.text()) }
      ReportCard(R.string.location_title, state.location, state.refreshing, clock) {
        LocationReport(it, clock)
      }
      ReportCard(R.string.streams_title, state.streams, state.refreshing, clock) {
        StreamsReport(it, clock, state.change, onChangeStream.takeIf { state.canRefresh })
      }
      ReportCard(R.string.uplinks_title, state.uplinks, state.refreshing, clock) {
        UplinksReport(it)
      }
    }
  }
}

@Composable
private fun <T> ReportCard(
  @StringRes title: Int,
  report: CacheView<T>,
  refreshing: Boolean,
  clock: Clock,
  content: @Composable (T) -> Unit,
) {
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
      if (report.value == null && refreshing) Message(R.string.detail_loading)
      report.notice?.takeIf { it.retryable }?.let { Message(it.text()) }
      report.value?.let { content(it) }
      report.updatedAt?.let { UpdatedAt(it, clock) }
    }
  }
}

@Composable
internal fun LocationReport(location: DeviceLocation, clock: Clock) {
  if (!location.gpsRunning) Message(R.string.location_gps_off)
  val fix = location.fix
  if (fix == null) {
    val lastFix = location.lastFix
    if (lastFix == null) {
      Message(R.string.location_no_fix)
    } else {
      Text(
        stringResource(R.string.location_fix_lost, relativeTime(location.since, clock)),
        style = MaterialTheme.typography.bodyMedium,
      )
      Coordinates(lastFix, R.string.location_last_fix)
    }
    return
  }
  Text(stringResource(fix.mode.text()), style = MaterialTheme.typography.bodyMedium)
  Coordinates(fix, R.string.location_coordinates)
  fix.horizontalErrorM?.let { Detail(stringResource(R.string.location_accuracy, it.roundToInt())) }
  fix.altitudeM?.let { Detail(stringResource(R.string.location_altitude, it.roundToInt())) }
  fix.speedMps?.let { Detail(stringResource(R.string.location_speed, it * MPS_TO_KMH)) }
  val used = location.satellitesUsed
  val visible = location.satellitesVisible
  if (used != null && visible != null) {
    Detail(pluralStringResource(R.plurals.location_satellites, visible, used, visible))
  }
}

/** Latitude and longitude with [label], when the fix has them. */
@Composable
private fun Coordinates(fix: GpsFix, @StringRes label: Int) {
  val latitude = fix.latitude ?: return
  val longitude = fix.longitude ?: return
  Text(
    stringResource(label, latitude, longitude),
    style = MaterialTheme.typography.bodyLarge,
  )
}

@StringRes
internal fun GpsFix.Mode.text(): Int =
  when (this) {
    GpsFix.Mode.TwoD -> R.string.location_fix_2d
    GpsFix.Mode.ThreeD -> R.string.location_fix_3d
    GpsFix.Mode.Unknown -> R.string.location_fix_other
  }

@Composable
internal fun Detail(text: String) {
  Text(text, style = MaterialTheme.typography.bodySmall)
}

internal fun relativeTime(time: Instant, clock: Clock): CharSequence =
  DateUtils.getRelativeTimeSpanString(
    time.toEpochMilli(),
    clock.millis(),
    DateUtils.MINUTE_IN_MILLIS,
  )
