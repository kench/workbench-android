package tv.kenley.workbench.core.network

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** A board's own Control API (Helios LLD 13), as Helios's web module answers it. */
class ControlApiSourceTest {
  private val server = MockWebServer()

  @Before fun start() = server.start()

  @After fun stop() = server.close()

  @Test
  fun readsTheBoardWithItsOwnClient() = runTest {
    server.enqueue(
      MockResponse.Builder()
        .addHeader("Content-Type", "application/json")
        .body(BOARD_DEVICES)
        .build(),
    )
    val source = controlApiSource(server.url("/").toString().trimEnd('/'), OkHttpClient())

    val devices = (source.devices() as ApiResult.Success).value

    assertEquals(listOf("d-01m8aq"), devices.map { it.id })
    assertEquals("0.19.0", devices.single().heliosVersion)
    val request = server.takeRequest()
    assertEquals("/v1/control/devices", request.url.encodedPath)
    // The board takes its session cookie, never a cloud token.
    assertNull(request.headers["Authorization"])
  }
}

private const val BOARD_DEVICES =
  """{"devices": [{"deviceId": "d-01m8aq", "thingName": "t-01m8aq", "role": "transcoder",
  "status": "active", "connected": false, "heliosVersion": "0.19.0"}]}"""
