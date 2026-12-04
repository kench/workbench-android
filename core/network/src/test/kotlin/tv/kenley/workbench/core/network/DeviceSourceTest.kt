package tv.kenley.workbench.core.network

import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import tv.kenley.workbench.contract.heliocontrol.apis.DefaultApi

class DeviceSourceTest {
  private val server = MockWebServer()
  private val tokens = FakeTokens()
  private lateinit var source: HeliosDeviceSource

  @Before
  fun start() {
    server.start()
    val client = OkHttpClient.Builder().addInterceptor(AuthInterceptor(tokens)).build()
    val api = DefaultApi(server.url("/").toString().trimEnd('/'), client)
    source = HeliosDeviceSource(api, configured = true)
  }

  @After
  fun stop() {
    server.close()
  }

  @Test
  fun devices_readsEveryPage() = runTest {
    server.enqueue(json(PAGE_1))
    server.enqueue(json(PAGE_2))

    val result = source.devices()

    assertEquals(
      ApiResult.Success(
        listOf(
          HeliosDevice(
            id = "d-2",
            thingName = "t-a",
            role = HeliosDevice.Role.Transcoder,
            enabled = false,
            connected = null,
            connectionChangedAt = null,
            heliosVersion = null,
          ),
          HeliosDevice(
            id = "d-1",
            thingName = "t-b",
            role = HeliosDevice.Role.Scanner,
            enabled = true,
            connected = true,
            connectionChangedAt = Instant.parse("2026-11-30T12:00:00Z"),
            heliosVersion = "0.12.0",
          ),
        ),
      ),
      result,
    )
    assertEquals("/v1/control/devices", server.takeRequest().url.encodedPath)
    assertEquals("page-2", server.takeRequest().url.queryParameter("nextToken"))
  }

  @Test
  fun devices_readsNamesAndSortsByWhatTheyreCalled() = runTest {
    server.enqueue(
      json(
        """{"devices":[
        {"deviceId":"d-1","thingName":"t-a","name":"raspberry Pi","role":"transcoder","status":"active"},
        {"deviceId":"d-2","thingName":"t-z","role":"transcoder","status":"active"},
        {"deviceId":"d-3","thingName":"t-b","name":"Check-in scanner","role":"scanner","status":"active"}
        ]}""",
      ),
    )

    val devices = (source.devices() as ApiResult.Success).value

    assertEquals(listOf("Check-in scanner", "raspberry Pi", "t-z"), devices.map { it.label })
    assertEquals(listOf("Check-in scanner", "raspberry Pi", null), devices.map { it.name })
  }

  @Test
  fun devices_newRoleFromANewerServer_isUnknown() = runTest {
    server.enqueue(
      json(
        """{"devices":[{"deviceId":"d-1","thingName":"t-1","role":"relay","status":"active"}]}""",
      ),
    )

    val result = source.devices() as ApiResult.Success

    assertEquals(HeliosDevice.Role.Unknown, result.value.single().role)
  }

  @Test
  fun devices_notConfigured() = runTest {
    val unconfigured = HeliosDeviceSource(DefaultApi("", OkHttpClient()), configured = false)

    assertEquals(ApiResult.Failure(ApiError.NotConfigured), unconfigured.devices())
  }

  @Test
  fun devices_notSignedIn() = runTest {
    tokens.token = null

    assertEquals(ApiResult.Failure(ApiError.NotSignedIn), source.devices())
  }

  @Test
  fun devices_clientError_namesTheErrorType() = runTest {
    server.enqueue(
      MockResponse.Builder()
        .code(429)
        .addHeader("X-Amzn-Errortype", "RateLimited:http://internal.amazon.com/coral/")
        .body("""{"message":"slow down"}""")
        .build(),
    )

    assertEquals(ApiResult.Failure(ApiError.Http(429, "RateLimited")), source.devices())
  }

  @Test
  fun devices_serverError() = runTest {
    server.enqueue(MockResponse.Builder().code(500).body("{}").build())

    assertEquals(ApiResult.Failure(ApiError.Http(500, null)), source.devices())
  }

  @Test
  fun devices_badResponse() = runTest {
    server.enqueue(json("""{"devices":[{"deviceId":"d-1"}]}"""))

    assertEquals(ApiResult.Failure(ApiError.BadResponse), source.devices())
  }

  @Test
  fun devices_offline() = runTest {
    server.close()

    assertEquals(ApiResult.Failure(ApiError.Offline), source.devices())
  }

  private fun json(body: String) =
    MockResponse.Builder()
      .code(200)
      .addHeader("Content-Type", "application/json")
      .body(body)
      .build()

  private companion object {
    const val PAGE_1 =
      """{"devices":[{"deviceId":"d-1","thingName":"t-b","role":"scanner","status":"active",
      "connected":true,"connectionChangedAt":"2026-11-30T12:00:00Z","heliosVersion":"0.12.0"}],
      "nextToken":"page-2"}"""
    const val PAGE_2 =
      """{"devices":[{"deviceId":"d-2","thingName":"t-a","role":"transcoder",
      "status":"disabled"}]}"""
  }
}
