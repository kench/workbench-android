package tv.kenley.workbench.core.network

import java.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import tv.kenley.workbench.contract.heliocontrol.apis.DefaultApi

class DeviceStreamsTest {
  private val server = MockWebServer()
  private lateinit var source: HeliosDeviceSource

  @Before
  fun start() {
    server.start()
    val client = OkHttpClient.Builder().addInterceptor(AuthInterceptor(FakeTokens())).build()
    source = HeliosDeviceSource(DefaultApi(server.url("/").toString().trimEnd('/'), client), true)
  }

  @After
  fun stop() {
    server.close()
  }

  @Test
  fun streams_mapsReportedAndDesiredStreams() = runTest {
    server.enqueue(json(STREAMS))

    assertEquals(ApiResult.Success(EXPECTED), source.streams(DEVICE))
    assertEquals("/v1/control/devices/$DEVICE/streams", server.takeRequest().url.encodedPath)
  }

  @Test
  fun streams_dropDestinationQueries_soPassphrasesAreNeverKept() = runTest {
    server.enqueue(json(STREAMS))

    val result = source.streams(DEVICE) as ApiResult.Success

    val cached = Json.encodeToString(result.value)
    assertFalse(cached, "passphrase" in cached || "streamid" in cached || "s3cret" in cached)
  }

  @Test
  fun streams_newValuesFromANewerServer_areUnknown() = runTest {
    server.enqueue(
      json(
        """{"streams":[{"streamId":"x","desired":{"state":"paused"},"pending":false,
        "reported":{"state":"paused","since":"$T0","source":{"ndi":{"name":"cam"}},
        "profile":"p","destination":"srt://h:1","bitrateKbps":1,"recording":{"state":"paused"}}}]}""",
      ),
    )

    val stream = (source.streams(DEVICE) as ApiResult.Success).value.streams.single()

    assertEquals(false, stream.wantedLive)
    assertEquals(HeliosStream.State.Unknown, stream.state)
    assertEquals(StreamSource.Unknown, stream.source)
    assertEquals(HeliosStream.Recording.Unknown, stream.recording)
  }

  @Test
  fun streams_mapEveryStateAndRecording() = runTest {
    val states =
      listOf("stopped", "waiting_for_input", "starting", "live", "reconnecting", "failed")
    val recordings = listOf("off", "idle", "recording", "unavailable", "disk_full", "error")
    val streams =
      states.zip(recordings).joinToString(",") { (state, recording) ->
        """{"streamId":"$state","desired":{"state":"live"},"pending":false,
        "reported":{"state":"$state","since":"$T0","source":{"test":{}},"profile":"p",
        "destination":"srt://h:1","bitrateKbps":1,"recording":{"state":"$recording"}}}"""
      }
    server.enqueue(json("""{"streams":[$streams]}"""))

    val result = (source.streams(DEVICE) as ApiResult.Success).value.streams

    assertEquals(HeliosStream.State.entries - HeliosStream.State.Unknown, result.map { it.state })
    assertEquals(
      HeliosStream.Recording.entries - HeliosStream.Recording.Unknown,
      result.map { it.recording },
    )
  }

  @Test
  fun streams_notConfigured() = runTest {
    val unconfigured = HeliosDeviceSource(DefaultApi("", OkHttpClient()), configured = false)

    assertEquals(ApiResult.Failure(ApiError.NotConfigured), unconfigured.streams(DEVICE))
  }

  @Test
  fun streams_roundTripThroughJson() {
    assertEquals(EXPECTED, Json.decodeFromString<DeviceStreams>(Json.encodeToString(EXPECTED)))
  }

  private fun json(body: String) =
    MockResponse.Builder()
      .code(200)
      .addHeader("Content-Type", "application/json")
      .body(body)
      .build()

  private companion object {
    const val DEVICE = "d-01JDEVICE0000000000000000"
    const val T0 = "2026-11-21T22:40:00Z"

    const val STREAMS =
      """{"streams":[
      {"streamId":"pocket","desired":{"state":"live"},"pending":false,
      "reported":{"state":"live","since":"$T0","source":{"rtmp":{"key":"ingest-1"}},"profile":"hevc",
      "destination":"srt://ingest.example.com:4001?streamid=publish/live/pocket&passphrase=s3cret",
      "bitrateKbps":3000,"encoder":{"fps":29.97,"bitrateKbps":2701.5},"activeLinks":1,
      "lastError":"link 2 down","recording":{"state":"recording"}}},
      {"streamId":"backpack","desired":{"state":"stopped","source":{"camera":{"video":"usb:1-1.3"}},
      "profile":"cam","destination":"srtla://10.0.0.1:5000#frag"},"pending":false},
      {"streamId":"pattern","desired":{"state":"live"},"pending":false,
      "reported":{"state":"waiting_for_input","since":"$T0","source":{"test":{"size":"1280x720"}},
      "profile":"hevc","destination":"srt://h.example.com:1","bitrateKbps":2000,
      "recording":{"state":"disk_full"}}}],
      "recording":{"dir":"/r","mounted":true,"full":false}}"""

    val EXPECTED =
      DeviceStreams(
        listOf(
          HeliosStream(
            id = "pocket",
            wantedLive = true,
            state = HeliosStream.State.Live,
            since = Instant.parse(T0),
            source = StreamSource.Rtmp("ingest-1"),
            profile = "hevc",
            destination = "srt://ingest.example.com:4001",
            bitrateKbps = 3000,
            fps = 29.97f.toDouble(),
            activeLinks = 1,
            lastError = "link 2 down",
            recording = HeliosStream.Recording.Recording,
          ),
          HeliosStream(
            id = "backpack",
            wantedLive = false,
            state = null,
            since = null,
            source = StreamSource.Camera("usb:1-1.3"),
            profile = "cam",
            destination = "srtla://10.0.0.1:5000",
            bitrateKbps = null,
            fps = null,
            activeLinks = null,
            lastError = null,
            recording = null,
          ),
          HeliosStream(
            id = "pattern",
            wantedLive = true,
            state = HeliosStream.State.WaitingForInput,
            since = Instant.parse(T0),
            source = StreamSource.Test("1280x720"),
            profile = "hevc",
            destination = "srt://h.example.com:1",
            bitrateKbps = 2000,
            fps = null,
            activeLinks = null,
            lastError = null,
            recording = HeliosStream.Recording.DiskFull,
          ),
        ),
      )
  }
}
