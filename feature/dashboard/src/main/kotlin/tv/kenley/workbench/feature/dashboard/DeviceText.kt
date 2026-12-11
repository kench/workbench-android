package tv.kenley.workbench.feature.dashboard

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import tv.kenley.workbench.core.card.CardNotice
import tv.kenley.workbench.core.network.HeliosDevice

@Composable
internal fun Message(@StringRes text: Int) {
  Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
}

/** What to say about [CardNotice] for Helios data. */
@StringRes
internal fun CardNotice.text(): Int =
  when (this) {
    CardNotice.NotSignedIn -> R.string.devices_not_signed_in
    CardNotice.SessionExpired -> R.string.devices_session_expired
    CardNotice.NotConfigured -> R.string.devices_not_configured
    CardNotice.Offline -> R.string.devices_offline
    CardNotice.Failed -> R.string.devices_failed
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

/**
 * The overview's first line: how many of [this] are online. A device whose connection the cloud
 * doesn't report is counted as not known, never as offline.
 */
internal fun List<HeliosDevice>.summary(resources: Resources): String {
  val unknown = count { it.enabled && it.connected == null }
  val reported = count { it.enabled && it.connected != null }
  return when {
    unknown == 0 -> resources.getQuantityString(R.plurals.devices_summary, size, online, size)
    reported == 0 -> resources.getQuantityString(R.plurals.devices_summary_unknown, size, size)
    else ->
      resources.getQuantityString(R.plurals.devices_summary_partly, size, online, size, unknown)
  }
}

/** How many of [this] are enabled and connected. */
internal val List<HeliosDevice>.online: Int
  get() = count { it.enabled && it.connected == true }
