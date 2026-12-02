package tv.kenley.workbench.core.network

import java.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import tv.kenley.workbench.contract.heliocontrol.apis.DefaultApi

class DeviceReportsTest {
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
  fun location_withAFix() = runTest {
    server.enqueue(json(LOCATION_FIX))

    assertEquals(ApiResult.Success(FIXED), source.location(DEVICE))
    assertEquals("/v1/control/devices/$DEVICE/location", server.takeRequest().url.encodedPath)
  }

  @Test
  fun location_lost_keepsTheLastFix() = runTest {
    server.enqueue(json(LOCATION_LOST))

    assertEquals(
      ApiResult.Success(
        DeviceLocation(
          gpsRunning = false,
          fix = null,
          lastFix = GpsFix(GpsFix.Mode.TwoD, Instant.parse(T0), 12.3, -98.7, null, null, null),
          since = Instant.parse(T1),
          satellitesUsed = null,
          satellitesVisible = null,
          reportedAt = null,
        ),
      ),
      source.location(DEVICE),
    )
  }

  @Test
  fun location_newModeFromANewerServer_isUnknown() = runTest {
    server.enqueue(
      json("""{"gpsd":"connected","receivers":[],"fix":{"mode":"rtk"},"since":"$T1"}"""),
    )

    val result = source.location(DEVICE) as ApiResult.Success

    assertEquals(GpsFix.Mode.Unknown, result.value.fix?.mode)
  }

  @Test
  fun uplinks_withPublicAddresses() = runTest {
    server.enqueue(json(UPLINKS))

    assertEquals(
      ApiResult.Success(
        DeviceUplinks(
          uplinks =
            listOf(
              Uplink(
                "eth0",
                "ethernet",
                "down",
                false,
                emptyList(),
                null,
                null,
                emptyList(),
                emptyList(),
              ),
              Uplink(
                name = "wlan0",
                kind = "wifi",
                operState = "up",
                carrier = true,
                ipv4 = listOf("192.168.5.12/24"),
                wifiSsid = "Bench",
                wifiSignalDbm = -38,
                bonds =
                  listOf(
                    Uplink.Bond("bond", Uplink.Bond.State.Standby),
                    Uplink.Bond("bond2", Uplink.Bond.State.Bonded),
                    Uplink.Bond("bond3", Uplink.Bond.State.Unknown),
                  ),
                sharesPublicAddressWith = listOf("eth1"),
                publicAddress = "203.0.113.7",
                publicAddressError = "timeout",
              ),
            ),
          reportedAt = Instant.parse(T1),
        ),
      ),
      source.uplinks(DEVICE),
    )
    val request = server.takeRequest().url
    assertEquals("/v1/control/devices/$DEVICE/uplinks", request.encodedPath)
    assertEquals("true", request.queryParameter("includePublicAddresses"))
  }

  @Test
  fun notConfigured() = runTest {
    val unconfigured = HeliosDeviceSource(DefaultApi("", OkHttpClient()), configured = false)

    assertEquals(ApiResult.Failure(ApiError.NotConfigured), unconfigured.location(DEVICE))
    assertEquals(ApiResult.Failure(ApiError.NotConfigured), unconfigured.uplinks(DEVICE))
  }

  @Test
  fun deviceNotFound() = runTest {
    server.enqueue(
      MockResponse.Builder()
        .code(404)
        .addHeader("X-Amzn-Errortype", "DeviceNotFound")
        .body("{}")
        .build(),
    )

    assertEquals(ApiResult.Failure(ApiError.Http(404, "DeviceNotFound")), source.uplinks(DEVICE))
  }

  @Test
  fun uplinkCachedBeforePublicAddresses_stillReads() {
    val old =
      """{"name":"eth0","kind":"ethernet","operState":"up","carrier":true,"ipv4":[],
      "wifiSsid":null,"wifiSignalDbm":null,"bonds":[],"sharesPublicAddressWith":[]}"""

    assertEquals(null, Json.decodeFromString<Uplink>(old).publicAddress)
  }

  @Test
  fun reports_roundTripThroughJson() {
    val decoded = Json.decodeFromString<DeviceLocation>(Json.encodeToString(FIXED))

    assertEquals(FIXED, decoded)
  }

  private fun json(body: String) =
    MockResponse.Builder()
      .code(200)
      .addHeader("Content-Type", "application/json")
      .body(body)
      .build()

  private companion object {
    const val DEVICE = "d-01JDEVICE0000000000000000"
    const val T0 = "2026-11-22T19:00:00Z"
    const val T1 = "2026-11-22T19:00:05Z"

    val FIXED =
      DeviceLocation(
        gpsRunning = true,
        fix = GpsFix(GpsFix.Mode.ThreeD, Instant.parse(T1), 12.5, -98.5, 2240.0, 1.5, 4.2),
        lastFix = null,
        since = Instant.parse(T0),
        satellitesUsed = 9,
        satellitesVisible = 14,
        reportedAt = Instant.parse(T1),
      )

    const val LOCATION_FIX =
      """{"gpsd":"connected","receivers":[{"path":"/dev/ttyACM0"}],"since":"$T0",
      "fix":{"mode":"3d","time":"$T1","latitude":12.5,"longitude":-98.5,"altitudeM":2240.0,
      "speedMps":1.5,"trackDeg":90.0,"horizontalErrorM":4.2},
      "satellites":{"used":9,"visible":14,"hdop":0.9},"reportedAt":"$T1"}"""

    const val LOCATION_LOST =
      """{"gpsd":"unavailable","receivers":[],"fix":{"mode":"none"},"since":"$T1",
      "lastFix":{"mode":"2d","time":"$T0","latitude":12.3,"longitude":-98.7}}"""

    const val UPLINKS =
      """{"uplinks":[
      {"interface":"eth0","kind":"ethernet","operState":"down","ipv4":[],"sourceRouted":false,
      "bonding":[],"carrier":false},
      {"interface":"wlan0","kind":"wifi","operState":"up","ipv4":["192.168.5.12/24"],
      "sourceRouted":true,"carrier":true,"wifi":{"ssid":"Bench","signalDbm":-38,"frequencyMhz":5240},
      "bonding":[{"output":"bond","state":"standby","sharesPublicAddressWith":"eth1"},
      {"output":"bond2","state":"bonded"},{"output":"bond3","state":"draining"}],
      "publicIpv4":{"sharesPublicAddressWith":["eth1"],"address":"203.0.113.7","checkedAt":"$T1",
      "error":"timeout","failedAt":"$T1"}}],
      "reportedAt":"$T1"}"""
  }
}
