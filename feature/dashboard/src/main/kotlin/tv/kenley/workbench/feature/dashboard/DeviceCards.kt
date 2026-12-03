package tv.kenley.workbench.feature.dashboard

import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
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
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceDetailRepository
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice
import tv.kenley.workbench.core.network.HeliosStream

/** The parameter naming a per-device card's device. */
internal const val DEVICE_ID = "deviceId"

internal val DEVICE_STATUS = CardTypeId("helios.device-status")
internal val DEVICE_LOCATION = CardTypeId("helios.device-location")
internal val DEVICE_UPLINKS = CardTypeId("helios.device-uplinks")
internal val DEVICE_STREAMS = CardTypeId("helios.device-streams")

/** A per-device card's data: which device, so a tap can open it, and what it shows of it. */
data class ForDevice<out T>(val deviceId: String, val value: T)

/**
 * One device's status: [device] is null once it's gone from the account. [uplinks] and
 * [liveStreams] are known once the device's reports have been fetched.
 */
data class DeviceStatus(
  val device: HeliosDevice?,
  val uplinks: Int? = null,
  val liveStreams: Int? = null,
)

/**
 * A card about one Helios device (Workbench LLD 3, section 3): a template per device in the
 * account, refreshing that device's reports. Tapping it opens the device.
 */
internal abstract class DeviceCard<T>(
  protected val auth: AuthRepository,
  protected val devices: DeviceRepository,
  protected val detail: DeviceDetailRepository,
  protected val clock: Clock,
) : CardType<ForDevice<T>> {
  override fun templates(): Flow<List<CardTemplate>> =
    combine(auth.state, devices.devices) { auth, cache ->
      cache.visibleTo(auth, refreshing = false).value.orEmpty().map {
        CardTemplate(id, mapOf(DEVICE_ID to it.id), it.thingName)
      }
    }

  override suspend fun refresh(instance: CardInstance, force: Boolean) {
    val owner = owner() ?: return
    detail.refresh(owner, instance.deviceId, maxAge(force))
  }

  override fun noticeText(notice: CardNotice) = notice.text()

  @Composable
  override fun Content(data: ForDevice<T>, size: CardSize, onAction: (CardAction) -> Unit) {
    Column(
      modifier =
        Modifier.fillMaxWidth().clickable(role = Role.Button) {
          onAction(CardAction.Open(DeviceDetailKey(data.deviceId)))
        },
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Body(data.value, size)
    }
  }

  /** What the card shows of the device at [size]. */
  @Composable protected abstract fun Body(value: T, size: CardSize)

  protected fun owner() = (auth.state.value as? AuthState.SignedIn)?.account?.subject

  protected fun maxAge(force: Boolean): Duration =
    if (force) Duration.ZERO else DeviceRepository.FRESH_FOR

  /** [report] as this card's state, for the person signed in. */
  protected fun <R : Any> reportState(
    instance: CardInstance,
    report: Flow<Cached<R?>>,
  ): Flow<CardState<ForDevice<R>>> =
    combine(auth.state, report) { auth, cache ->
      cache.visibleTo(auth, refreshing = false).toCardState().forDevice(instance.deviceId)
    }
}

internal val CardInstance.deviceId: String
  get() = params[DEVICE_ID].orEmpty()

private fun <R> CardState<R>.forDevice(deviceId: String): CardState<ForDevice<R>> =
  when (this) {
    CardState.Loading -> CardState.Loading
    is CardState.Unavailable -> this
    is CardState.Ready -> CardState.Ready(ForDevice(deviceId, data), updatedAt, notice)
  }

/** `helios.device-status`: role, connection and since when; large adds uplinks and live streams. */
internal class DeviceStatusCard
@Inject
constructor(
  auth: AuthRepository,
  devices: DeviceRepository,
  detail: DeviceDetailRepository,
  clock: Clock,
) : DeviceCard<DeviceStatus>(auth, devices, detail, clock) {
  override val id = DEVICE_STATUS
  override val title = R.string.device_card_status
  override val sizes = CardSize.entries.toSet()

  override fun state(instance: CardInstance): Flow<CardState<ForDevice<DeviceStatus>>> {
    val id = instance.deviceId
    return combine(auth.state, devices.devices, detail.uplinks(id), detail.streams(id)) {
      auth,
      cache,
      uplinks,
      streams ->
      val status =
        cache.visibleTo(auth, refreshing = false).toCardState().map { list ->
          DeviceStatus(
            device = list.firstOrNull { it.id == id },
            uplinks = uplinks.visibleTo(auth, refreshing = false).value?.uplinks?.size,
            liveStreams =
              streams.visibleTo(auth, refreshing = false).value?.streams?.count {
                it.state == HeliosStream.State.Live
              },
          )
        }
      status.forDevice(id)
    }
  }

  override suspend fun refresh(instance: CardInstance, force: Boolean) {
    val owner = owner() ?: return
    devices.refresh(owner, maxAge(force))
    // Only large cards show the counts from the device's reports.
    if (instance.size == CardSize.Large) detail.refresh(owner, instance.deviceId, maxAge(force))
  }

  override fun widgetLines(
    data: ForDevice<DeviceStatus>,
    size: CardSize,
    resources: Resources,
  ): List<String> {
    val device = data.value.device ?: return listOf(resources.getString(R.string.device_card_gone))
    return listOf(
      resources.getString(
        R.string.detail_summary,
        resources.getString(device.role.text()),
        resources.getString(device.statusText()),
      ),
    )
  }

  @Composable
  override fun Body(value: DeviceStatus, size: CardSize) {
    val device = value.device
    if (device == null) {
      Message(R.string.device_card_gone)
      return
    }
    Text(
      stringResource(
        R.string.detail_summary,
        stringResource(device.role.text()),
        stringResource(device.statusText()),
      ),
      style = MaterialTheme.typography.bodyLarge,
    )
    if (size == CardSize.Small) return
    device.connectionChangedAt?.let {
      Detail(stringResource(R.string.device_card_since, relativeTime(it, clock)))
    }
    device.heliosVersion?.let { Detail(stringResource(R.string.device_card_version, it)) }
    if (size == CardSize.Large) {
      val counts =
        listOfNotNull(
          value.uplinks?.let { pluralStringResource(R.plurals.device_card_uplinks, it, it) },
          value.liveStreams?.let { pluralStringResource(R.plurals.device_card_live, it, it) },
        )
      if (counts.isNotEmpty()) Detail(counts.joinToString(" · "))
    }
  }
}

/** `helios.device-location`: the latest GPS fix. */
internal class DeviceLocationCard
@Inject
constructor(
  auth: AuthRepository,
  devices: DeviceRepository,
  detail: DeviceDetailRepository,
  clock: Clock,
) : DeviceCard<DeviceLocation>(auth, devices, detail, clock) {
  override val id = DEVICE_LOCATION
  override val title = R.string.device_card_location
  override val sizes = setOf(CardSize.Medium, CardSize.Large)

  override fun state(instance: CardInstance) =
    reportState(instance, detail.location(instance.deviceId))

  override fun widgetLines(data: ForDevice<DeviceLocation>, size: CardSize, resources: Resources) =
    listOf(
      data.value.fix?.let { fix ->
        val mode = resources.getString(fix.mode.text())
        val latitude = fix.latitude
        val longitude = fix.longitude
        if (latitude == null || longitude == null) {
          mode
        } else {
          resources.getString(
            R.string.detail_summary,
            mode,
            resources.getString(R.string.location_coordinates, latitude, longitude),
          )
        }
      } ?: resources.getString(R.string.location_no_fix),
    )

  @Composable
  override fun Body(value: DeviceLocation, size: CardSize) {
    LocationReport(value, clock)
  }
}

/** `helios.device-uplinks`: each uplink's state and addresses. */
internal class DeviceUplinksCard
@Inject
constructor(
  auth: AuthRepository,
  devices: DeviceRepository,
  detail: DeviceDetailRepository,
  clock: Clock,
) : DeviceCard<DeviceUplinks>(auth, devices, detail, clock) {
  override val id = DEVICE_UPLINKS
  override val title = R.string.device_card_uplinks
  override val sizes = setOf(CardSize.Medium, CardSize.Large)

  override fun state(instance: CardInstance) =
    reportState(instance, detail.uplinks(instance.deviceId))

  override fun widgetLines(data: ForDevice<DeviceUplinks>, size: CardSize, resources: Resources) =
    data.value.uplinks
      .ifEmpty { null }
      ?.map {
        resources.getString(R.string.detail_summary, it.name, it.operState)
      } ?: listOf(resources.getString(R.string.uplinks_empty))

  @Composable
  override fun Body(value: DeviceUplinks, size: CardSize) {
    UplinksReport(value)
  }
}

/** `helios.device-streams`: small counts the live ones; larger shows each stream. */
internal class DeviceStreamsCard
@Inject
constructor(
  auth: AuthRepository,
  devices: DeviceRepository,
  detail: DeviceDetailRepository,
  clock: Clock,
) : DeviceCard<DeviceStreams>(auth, devices, detail, clock) {
  override val id = DEVICE_STREAMS
  override val title = R.string.device_card_streams
  override val sizes = CardSize.entries.toSet()

  override fun state(instance: CardInstance) =
    reportState(instance, detail.streams(instance.deviceId))

  override fun widgetLines(
    data: ForDevice<DeviceStreams>,
    size: CardSize,
    resources: Resources,
  ): List<String> {
    val streams = data.value.streams
    if (streams.isEmpty()) return listOf(resources.getString(R.string.streams_empty))
    val live = streams.count { it.state == HeliosStream.State.Live }
    val summary =
      resources.getQuantityString(
        R.plurals.device_card_streams_live,
        streams.size,
        live,
        streams.size,
      )
    val each =
      if (size == CardSize.Small) {
        emptyList()
      } else {
        streams.map {
          resources.getString(R.string.detail_summary, it.id, resources.getString(it.stateText()))
        }
      }
    return listOf(summary) + each
  }

  @Composable
  override fun Body(value: DeviceStreams, size: CardSize) {
    if (size != CardSize.Small) {
      StreamsReport(value, clock)
      return
    }
    val live = value.streams.count { it.state == HeliosStream.State.Live }
    if (value.streams.isEmpty()) {
      Message(R.string.streams_empty)
    } else {
      Text(
        pluralStringResource(
          R.plurals.device_card_streams_live,
          value.streams.size,
          live,
          value.streams.size,
        ),
        style = MaterialTheme.typography.bodyLarge,
      )
    }
  }
}

private fun <T, R> CardState<T>.map(transform: (T) -> R): CardState<R> =
  when (this) {
    CardState.Loading -> CardState.Loading
    is CardState.Unavailable -> this
    is CardState.Ready -> CardState.Ready(transform(data), updatedAt, notice)
  }
