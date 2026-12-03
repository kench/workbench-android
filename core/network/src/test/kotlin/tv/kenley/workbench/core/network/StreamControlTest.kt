package tv.kenley.workbench.core.network

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

class StreamControlTest {
  private val server = MockWebServer()
  private val tokens = FakeTokens()

  @Before fun start() = server.start()

  @After fun stop() = server.close()

  private fun TestScope.control(configured: Boolean = true) =
    HttpStreamControl(
      server.url("/").toString().trimEnd('/'),
      OkHttpClient.Builder().addInterceptor(AuthInterceptor(tokens)).build(),
      configured,
      StandardTestDispatcher(testScheduler),
    )

  private fun answer(code: Int, errorType: String? = null) =
    server.enqueue(
      MockResponse.Builder()
        .code(code)
        .apply { errorType?.let { addHeader("X-Amzn-Errortype", it) } }
        .body("""{"message": "..."}""")
        .build(),
    )

  @Test
  fun startAndStop_postWithAFreshClientToken() = runTest {
    answer(202)
    answer(202)
    val control = control()

    assertEquals(ApiResult.Success(Unit), control.start("d-1", "main"))
    assertEquals(ApiResult.Success(Unit), control.stop("d-1", "main"))

    val start = server.takeRequest()
    assertEquals("POST", start.method)
    assertEquals("/v1/control/devices/d-1/streams/main/start", start.url.encodedPath)
    assertEquals("Bearer token-1", start.headers["Authorization"])
    val stop = server.takeRequest()
    assertEquals("/v1/control/devices/d-1/streams/main/stop", stop.url.encodedPath)
    assertNotEquals(clientToken(start.body?.utf8()), clientToken(stop.body?.utf8()))
  }

  @Test
  fun refusals_keepTheirStatusAndType() = runTest {
    answer(409, "StreamChangeRefused:http://internal.amazon.com/coral/tv.kenley/")
    answer(403)
    val control = control()

    assertEquals(
      ApiResult.Failure(ApiError.Http(409, "StreamChangeRefused")),
      control.start("d-1", "main"),
    )
    assertEquals(ApiResult.Failure(ApiError.Http(403, null)), control.stop("d-1", "main"))
  }

  @Test
  fun withoutAnAnswer_isOffline() = runTest {
    server.close()

    assertEquals(ApiResult.Failure(ApiError.Offline), control().start("d-1", "main"))
  }

  @Test
  fun withoutASession_isNotSignedIn() = runTest {
    tokens.token = null

    assertEquals(ApiResult.Failure(ApiError.NotSignedIn), control().start("d-1", "main"))
    assertEquals(0, server.requestCount)
  }

  @Test
  fun unconfigured_callsNothing() = runTest {
    assertEquals(
      ApiResult.Failure(ApiError.NotConfigured),
      control(configured = false).start("d-1", "main"),
    )
    assertEquals(0, server.requestCount)
  }

  @Test
  fun forABoard_usesItsClient() = runTest {
    answer(202)

    val control = controlApiStreams(server.url("/").toString().trimEnd('/'), OkHttpClient())

    assertEquals(ApiResult.Success(Unit), control.start("d-1", "main"))
    assertEquals(null, server.takeRequest().headers["Authorization"])
  }

  private fun clientToken(body: String?) =
    Json.parseToJsonElement(body!!).jsonObject.getValue("clientToken").jsonPrimitive.content
}
