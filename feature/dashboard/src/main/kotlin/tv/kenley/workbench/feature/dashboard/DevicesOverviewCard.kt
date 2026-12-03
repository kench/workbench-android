package tv.kenley.workbench.feature.dashboard

import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import tv.kenley.workbench.core.auth.AuthRepository
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.card.CardAction
import tv.kenley.workbench.core.card.CardInstance
import tv.kenley.workbench.core.card.CardNotice
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardState
import tv.kenley.workbench.core.card.CardTemplate
import tv.kenley.workbench.core.card.CardType
import tv.kenley.workbench.core.card.CardTypeId
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.HeliosDevice

/** How many devices a medium widget lists. */
private const val WIDGET_DEVICES = 3

/** `helios.devices-overview`: who's online, at a glance (Workbench LLD 3, section 3). */
internal val DEVICES_OVERVIEW = CardTypeId("helios.devices-overview")

/**
 * The Helios devices overview card: how many are online, and at medium and large sizes the list,
 * each opening its device. There's one of it.
 */
internal class DevicesOverviewCard
@Inject
constructor(private val auth: AuthRepository, private val devices: DeviceRepository) :
  CardType<List<HeliosDevice>> {
  override val id = DEVICES_OVERVIEW
  override val title = R.string.devices_title
  override val sizes = CardSize.entries.toSet()

  override fun templates(): Flow<List<CardTemplate>> = flowOf(listOf(CardTemplate(id)))

  override fun state(instance: CardInstance): Flow<CardState<List<HeliosDevice>>> =
    combine(auth.state, devices.devices) { auth, cache ->
      cache.visibleTo(auth, refreshing = false).toCardState()
    }

  override suspend fun refresh(instance: CardInstance, force: Boolean) {
    val owner = (auth.state.value as? AuthState.SignedIn)?.account?.subject ?: return
    devices.refresh(owner, if (force) Duration.ZERO else DeviceRepository.FRESH_FOR)
  }

  override fun noticeText(notice: CardNotice) = notice.text()

  override fun widgetLines(data: List<HeliosDevice>, size: CardSize, resources: Resources) =
    if (data.isEmpty()) {
      listOf(resources.getString(R.string.devices_empty))
    } else {
      val summary =
        resources.getQuantityString(R.plurals.devices_summary, data.size, data.online, data.size)
      val devices =
        if (size == CardSize.Small) {
          emptyList()
        } else {
          data.take(WIDGET_DEVICES).map {
            resources.getString(
              R.string.detail_summary,
              it.thingName,
              resources.getString(it.statusText()),
            )
          }
        }
      listOf(summary) + devices
    }

  @Composable
  override fun Content(
    data: List<HeliosDevice>,
    size: CardSize,
    onAction: (CardAction) -> Unit,
  ) {
    if (data.isEmpty()) {
      Message(R.string.devices_empty)
      return
    }
    Text(
      pluralStringResource(R.plurals.devices_summary, data.size, data.online, data.size),
      style = MaterialTheme.typography.bodyLarge,
    )
    if (size == CardSize.Small) return
    for (device in data) {
      DeviceRow(device) { onAction(CardAction.Open(DeviceDetailKey(device.id))) }
    }
  }
}

@Composable
private fun DeviceRow(device: HeliosDevice, onOpen: () -> Unit) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(role = Role.Button, onClick = onOpen)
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
