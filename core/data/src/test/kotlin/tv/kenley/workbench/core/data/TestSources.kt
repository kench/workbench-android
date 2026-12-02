package tv.kenley.workbench.core.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceSource
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice

class FakeDeviceSource : DeviceSource {
  var result: ApiResult<List<HeliosDevice>> = ApiResult.Success(emptyList())
  var location: ApiResult<DeviceLocation> = ApiResult.Success(sampleLocation())
  var uplinks: ApiResult<DeviceUplinks> = ApiResult.Success(DeviceUplinks(emptyList(), null))
  var streams: ApiResult<DeviceStreams> = ApiResult.Success(DeviceStreams(emptyList()))
  var calls = 0
  val reportCalls = mutableListOf<String>()

  override suspend fun devices(): ApiResult<List<HeliosDevice>> = result.also { calls++ }

  override suspend fun location(deviceId: String) = location.also {
    reportCalls += "location:$deviceId"
  }

  override suspend fun uplinks(deviceId: String) = uplinks.also {
    reportCalls += "uplinks:$deviceId"
  }

  override suspend fun streams(deviceId: String) = streams.also {
    reportCalls += "streams:$deviceId"
  }
}

/** A location report; [satellites] tells reports apart. */
fun sampleLocation(satellites: Int? = null) =
  DeviceLocation(
    gpsRunning = true,
    fix = null,
    lastFix = null,
    since = Instant.parse("2026-11-30T11:00:00Z"),
    satellitesUsed = satellites,
    satellitesVisible = null,
    reportedAt = null,
  )

class TestClock(var now: Instant) : Clock() {
  override fun instant(): Instant = now

  override fun getZone(): ZoneId = ZoneOffset.UTC

  override fun withZone(zone: ZoneId): Clock = this
}
