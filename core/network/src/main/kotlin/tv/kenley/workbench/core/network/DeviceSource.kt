package tv.kenley.workbench.core.network

import javax.inject.Inject
import tv.kenley.workbench.contract.heliocontrol.apis.DefaultApi
import tv.kenley.workbench.contract.heliocontrol.models.DeviceRole
import tv.kenley.workbench.contract.heliocontrol.models.DeviceStatus
import tv.kenley.workbench.contract.heliocontrol.models.DeviceSummary

/** More pages than this means something is wrong; stop rather than loop. */
private const val MAX_PAGES = 20

/**
 * The signed-in person's Helios devices, straight from the Control API. The app reads them through
 * `:core:data`'s cache instead (LLD 2, section 8).
 */
interface DeviceSource {
  suspend fun devices(): ApiResult<List<HeliosDevice>>
}

internal class HeliosDeviceSource
@Inject
constructor(private val api: DefaultApi, @HeliosControlConfigured private val configured: Boolean) :
  DeviceSource {
  override suspend fun devices(): ApiResult<List<HeliosDevice>> {
    if (!configured) return ApiResult.Failure(ApiError.NotConfigured)
    return apiCall { allDevices() }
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
    return devices.sortedBy { it.thingName }
  }
}

private fun DeviceSummary.toHeliosDevice() =
  HeliosDevice(
    id = deviceId,
    thingName = thingName,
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
