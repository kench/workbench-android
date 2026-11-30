package tv.kenley.workbench.core.network

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {
  private val server = MockWebServer()
  private val tokens = FakeTokens()
  private val client = OkHttpClient.Builder().addInterceptor(AuthInterceptor(tokens)).build()

  @Before
  fun start() {
    server.start()
  }

  @After
  fun stop() {
    server.close()
  }

  @Test
  fun addsTheAccessToken() {
    server.enqueue(MockResponse.Builder().code(200).build())

    assertEquals(200, call())
    assertEquals("Bearer token-1", server.takeRequest().headers["Authorization"])
    assertEquals(emptyList<String>(), tokens.rejected)
  }

  @Test
  fun unauthorized_refreshesOnceAndRetries() {
    server.enqueue(MockResponse.Builder().code(401).build())
    server.enqueue(MockResponse.Builder().code(200).build())

    assertEquals(200, call())
    assertEquals("Bearer token-1", server.takeRequest().headers["Authorization"])
    assertEquals("Bearer token-2", server.takeRequest().headers["Authorization"])
    assertEquals(listOf("token-1"), tokens.rejected)
  }

  @Test
  fun unauthorizedAgain_returnsTheSecondAnswer() {
    server.enqueue(MockResponse.Builder().code(401).build())
    server.enqueue(MockResponse.Builder().code(401).build())

    assertEquals(401, call())
    assertEquals(2, server.requestCount)
  }

  @Test
  fun notSignedIn_throws() {
    tokens.token = null

    assertTrue(runCatching { call() }.exceptionOrNull() is NotSignedInException)
    assertEquals(0, server.requestCount)
  }

  @Test
  fun sessionEndsOnRefresh_throws() {
    tokens.refreshed = null
    server.enqueue(MockResponse.Builder().code(401).build())

    assertTrue(runCatching { call() }.exceptionOrNull() is NotSignedInException)
  }

  private fun call(): Int =
    client.newCall(Request.Builder().url(server.url("/")).build()).execute().use { it.code }
}
