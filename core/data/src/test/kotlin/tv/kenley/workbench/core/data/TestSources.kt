package tv.kenley.workbench.core.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import tv.kenley.workbench.core.local.BoardLinks
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceSource
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.HeliosDevice
import tv.kenley.workbench.core.network.StreamControl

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

/** Boards on this network: [linked] is what discovery found, [sources] what each device reads. */
class FakeBoardLinks : BoardLinks {
  override val linked = MutableStateFlow<Map<String, LocalBoard>>(emptyMap())
  val sources = mutableMapOf<String, DeviceSource>()
  val streams = mutableMapOf<String, StreamControl>()

  override fun sourceFor(deviceId: String): DeviceSource? = sources[deviceId]

  override fun streamsFor(deviceId: String): StreamControl? = streams[deviceId]
}

/** Stream changes that answer [result] and are noted in [calls], as `start:d-1/main`. */
class FakeStreamControl(var result: ApiResult<Unit> = ApiResult.Success(Unit)) : StreamControl {
  val calls = mutableListOf<String>()

  override suspend fun start(deviceId: String, streamId: String) = result.also {
    calls += "start:$deviceId/$streamId"
  }

  override suspend fun stop(deviceId: String, streamId: String) = result.also {
    calls += "stop:$deviceId/$streamId"
  }
}

/** Counts the times the cache changed. */
class CountingCacheListener : CacheListener {
  var changes = 0

  override suspend fun cacheChanged() {
    changes++
  }
}
