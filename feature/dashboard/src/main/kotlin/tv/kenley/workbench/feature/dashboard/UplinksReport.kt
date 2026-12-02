package tv.kenley.workbench.feature.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.Uplink

/** Each of a device's network interfaces: kind, state, addresses and bonding (LLD 3, section 3). */
@Composable
internal fun UplinksReport(report: DeviceUplinks) {
  if (report.uplinks.isEmpty()) {
    Message(R.string.uplinks_empty)
    return
  }
  for (uplink in report.uplinks) {
    Column {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          stringResource(R.string.uplink_name, uplink.name, stringResource(uplink.kindText())),
          style = MaterialTheme.typography.bodyMedium,
        )
        Text(uplink.stateText(), style = MaterialTheme.typography.labelLarge)
      }
      uplink.wifiSsid?.let { ssid ->
        Detail(
          uplink.wifiSignalDbm?.let { stringResource(R.string.uplink_wifi_signal, ssid, it) }
            ?: stringResource(R.string.uplink_wifi, ssid),
        )
      }
      if (uplink.ipv4.isNotEmpty()) Detail(uplink.ipv4.joinToString())
      uplink.publicAddress?.let { Detail(stringResource(R.string.uplink_public_address, it)) }
      uplink.publicAddressError?.let {
        Detail(stringResource(R.string.uplink_public_address_failed, it))
      }
      for (bond in uplink.bonds) Detail(bondText(bond, uplink.sharesPublicAddressWith))
    }
  }
}

@StringRes
private fun Uplink.kindText(): Int =
  when (kind) {
    "ethernet" -> R.string.uplink_kind_ethernet
    "wifi" -> R.string.uplink_kind_wifi
    "cellular" -> R.string.uplink_kind_cellular
    "virtual" -> R.string.uplink_kind_virtual
    else -> R.string.uplink_kind_other
  }

/** The kernel's state, in words where the app knows it. */
@Composable
private fun Uplink.stateText(): String =
  when (operState) {
    "up" -> stringResource(R.string.uplink_up)
    "down" -> stringResource(R.string.uplink_down)
    "dormant" -> stringResource(R.string.uplink_dormant)
    else -> operState
  }

@Composable
private fun bondText(bond: Uplink.Bond, sharesWith: List<String>): String =
  when (bond.state) {
    Uplink.Bond.State.Bonded -> stringResource(R.string.uplink_bonded, bond.output)
    Uplink.Bond.State.Standby ->
      if (sharesWith.isEmpty()) stringResource(R.string.uplink_standby, bond.output)
      else stringResource(R.string.uplink_standby_shared, bond.output, sharesWith.joinToString())
    Uplink.Bond.State.Unknown -> stringResource(R.string.uplink_bond_other, bond.output)
  }
