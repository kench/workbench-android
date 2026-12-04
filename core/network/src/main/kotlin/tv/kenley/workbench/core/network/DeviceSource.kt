package tv.kenley.workbench.core.network

import javax.inject.Inject
import tv.kenley.workbench.contract.heliocontrol.apis.DefaultApi
import tv.kenley.workbench.contract.heliocontrol.models.DesiredState
import tv.kenley.workbench.contract.heliocontrol.models.DeviceRole
import tv.kenley.workbench.contract.heliocontrol.models.DeviceStatus
import tv.kenley.workbench.contract.heliocontrol.models.DeviceSummary
import tv.kenley.workbench.contract.heliocontrol.models.GetDeviceLocationResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.GetDeviceUplinksResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.GpsFix as ApiGpsFix
import tv.kenley.workbench.contract.heliocontrol.models.GpsFixMode
import tv.kenley.workbench.contract.heliocontrol.models.GpsdState
import tv.kenley.workbench.contract.heliocontrol.models.RecordingState
import tv.kenley.workbench.contract.heliocontrol.models.Source
import tv.kenley.workbench.contract.heliocontrol.models.StreamDescription
import tv.kenley.workbench.contract.heliocontrol.models.StreamState
import tv.kenley.workbench.contract.heliocontrol.models.Uplink as ApiUplink
import tv.kenley.workbench.contract.heliocontrol.models.UplinkBondingState

/** More pages than this means something is wrong; stop rather than loop. */
private const val MAX_PAGES = 20

/**
 * The signed-in person's Helios devices, straight from the Control API. The app reads them through
 * `:core:data`'s cache instead (LLD 2, section 8).
 */
interface DeviceSource {
  suspend fun devices(): ApiResult<List<HeliosDevice>>

  suspend fun location(deviceId: String): ApiResult<DeviceLocation>

  suspend fun uplinks(deviceId: String): ApiResult<DeviceUplinks>

  suspend fun streams(deviceId: String): ApiResult<DeviceStreams>
}

internal class HeliosDeviceSource
@Inject
constructor(private val api: DefaultApi, @HeliosControlConfigured private val configured: Boolean) :
  DeviceSource {
  override suspend fun devices(): ApiResult<List<HeliosDevice>> {
    if (!configured) return ApiResult.Failure(ApiError.NotConfigured)
    return apiCall { allDevices() }
  }

  override suspend fun location(deviceId: String): ApiResult<DeviceLocation> =
    if (configured) apiCall { api.getDeviceLocation(deviceId).toLocation() }
    else ApiResult.Failure(ApiError.NotConfigured)

  // Without public addresses: they're personal data the app doesn't need.
  override suspend fun streams(deviceId: String): ApiResult<DeviceStreams> =
    if (configured)
      apiCall { DeviceStreams(api.listStreams(deviceId).streams.map { it.toStream() }) }
    else ApiResult.Failure(ApiError.NotConfigured)

  override suspend fun uplinks(deviceId: String): ApiResult<DeviceUplinks> =
    if (configured) {
      apiCall { api.getDeviceUplinks(deviceId, includePublicAddresses = false).toUplinks() }
    } else {
      ApiResult.Failure(ApiError.NotConfigured)
    }

  private suspend fun allDevices(): List<HeliosDevice> {
    val devices = mutableListOf<HeliosDevice>()
    var nextToken: String? = null
    var pages = 0
    do {
      val page = api.listDevices(nextToken = nextToken)
      page.devices.mapTo(devices) { it.toHeliosDevice() }
      nextToken = page.nextToken
      pages++
    } while (nextToken != null && pages < MAX_PAGES)
    return devices.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
  }
}

private fun DeviceSummary.toHeliosDevice() =
  HeliosDevice(
    id = deviceId,
    thingName = thingName,
    name = name,
    role =
      when (role) {
        DeviceRole.SCANNER -> HeliosDevice.Role.Scanner
        DeviceRole.TRANSCODER -> HeliosDevice.Role.Transcoder
        DeviceRole.UNKNOWN_DEFAULT_OPEN_API -> HeliosDevice.Role.Unknown
      },
    enabled = status == DeviceStatus.ACTIVE,
    connected = connected,
    connectionChangedAt = connectionChangedAt?.toInstant(),
    heliosVersion = heliosVersion,
  )

private fun StreamDescription.toStream(): HeliosStream {
  val reported = reported
  return HeliosStream(
    id = streamId,
    wantedLive = desired.state == DesiredState.LIVE,
    state = reported?.state?.toState(),
    since = reported?.since?.toInstant(),
    source = (reported?.source ?: desired.source)?.toSource(),
    profile = reported?.profile ?: desired.profile,
    destination = (reported?.destination ?: desired.destination)?.withoutQuery(),
    bitrateKbps = reported?.bitrateKbps?.toInt(),
    fps = reported?.encoder?.fps?.toDouble(),
    activeLinks = reported?.activeLinks?.toInt(),
    lastError = reported?.lastError,
    recording = reported?.recording?.state?.toRecording(),
  )
}

private fun StreamState.toState() =
  when (this) {
    StreamState.STOPPED -> HeliosStream.State.Stopped
    StreamState.WAITING_FOR_INPUT -> HeliosStream.State.WaitingForInput
    StreamState.STARTING -> HeliosStream.State.Starting
    StreamState.LIVE -> HeliosStream.State.Live
    StreamState.RECONNECTING -> HeliosStream.State.Reconnecting
    StreamState.FAILED -> HeliosStream.State.Failed
    StreamState.UNKNOWN_DEFAULT_OPEN_API -> HeliosStream.State.Unknown
  }

private fun RecordingState.toRecording() =
  when (this) {
    RecordingState.OFF -> HeliosStream.Recording.Off
    RecordingState.IDLE -> HeliosStream.Recording.Idle
    RecordingState.RECORDING -> HeliosStream.Recording.Recording
    RecordingState.UNAVAILABLE -> HeliosStream.Recording.Unavailable
    RecordingState.DISK_FULL -> HeliosStream.Recording.DiskFull
    RecordingState.ERROR -> HeliosStream.Recording.Error
    RecordingState.UNKNOWN_DEFAULT_OPEN_API -> HeliosStream.Recording.Unknown
  }

/** The union's one member; one from a newer server is [StreamSource.Unknown]. */
private fun Source.toSource(): StreamSource =
  camera?.let { StreamSource.Camera(it.video) }
    ?: rtmp?.let { StreamSource.Rtmp(it.key) }
    ?: test?.let { StreamSource.Test(it.propertySize) }
    ?: StreamSource.Unknown

/** `srt://host:port?streamid=...&passphrase=...` without its query, which can hold a secret. */
private fun String.withoutQuery() = substringBefore('?').substringBefore('#')

private fun GetDeviceLocationResponseContent.toLocation() =
  DeviceLocation(
    gpsRunning = gpsd == GpsdState.CONNECTED,
    fix = fix.toFix(),
    lastFix = lastFix?.toFix(),
    since = since.toInstant(),
    satellitesUsed = satellites?.used?.toInt(),
    satellitesVisible = satellites?.visible?.toInt(),
    reportedAt = reportedAt?.toInstant(),
  )

/** Null when there's no fix. */
private fun ApiGpsFix.toFix(): GpsFix? =
  GpsFix(
    mode =
      when (mode) {
        GpsFixMode.NONE -> return null
        GpsFixMode._2D -> GpsFix.Mode.TwoD
        GpsFixMode._3D -> GpsFix.Mode.ThreeD
        GpsFixMode.UNKNOWN_DEFAULT_OPEN_API -> GpsFix.Mode.Unknown
      },
    time = time?.toInstant(),
    latitude = latitude,
    longitude = longitude,
    altitudeM = altitudeM,
    speedMps = speedMps,
    horizontalErrorM = horizontalErrorM,
  )

private fun GetDeviceUplinksResponseContent.toUplinks() =
  DeviceUplinks(uplinks = uplinks.map { it.toUplink() }, reportedAt = reportedAt?.toInstant())

private fun ApiUplink.toUplink() =
  Uplink(
    name = `interface`,
    kind = kind,
    operState = operState,
    carrier = carrier,
    ipv4 = ipv4,
    wifiSsid = wifi?.ssid,
    wifiSignalDbm = wifi?.signalDbm?.toInt(),
    bonds =
      bonding.map { bond ->
        Uplink.Bond(
          output = bond.output,
          state =
            when (bond.state) {
              UplinkBondingState.BONDED -> Uplink.Bond.State.Bonded
              UplinkBondingState.STANDBY -> Uplink.Bond.State.Standby
              UplinkBondingState.UNKNOWN_DEFAULT_OPEN_API -> Uplink.Bond.State.Unknown
            },
        )
      },
    sharesPublicAddressWith = publicIpv4?.sharesPublicAddressWith.orEmpty(),
  )
