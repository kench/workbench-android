package tv.kenley.workbench.core.local

import java.net.InetAddress
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Dns
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class BoardSessionsTest {
  private val server = MockWebServer()
  private val passwords = FakeBoardPasswords()
  private val known = KnownBoards()
  private lateinit var board: LocalBoard

  @Before
  fun start() {
    server.start()
    board =
      LocalBoard("pocket", server.hostName, server.port, listOf(InetAddress.getLoopbackAddress()))
  }

  @After
  fun stop() {
    server.close()
  }

  private fun TestScope.sessions() =
    HttpBoardSessions(known, passwords, StandardTestDispatcher(testScheduler))

  private fun answer(code: Int, vararg headers: Pair<String, String>) =
    server.enqueue(
      MockResponse.Builder()
        .code(code)
        .apply { headers.forEach { (name, value) -> addHeader(name, value) } }
        .build(),
    )

  @Test
  fun signIn_savesThePasswordAndKeepsTheSession() = runTest {
    answer(
      204,
      "Set-Cookie" to "helios-session=abc; HttpOnly; SameSite=Strict; Path=/; Max-Age=600",
    )
    answer(200)
    val sessions = sessions()

    assertEquals(BoardAccess.SignedIn, sessions.signIn(board, "s3cretpw"))
    assertEquals(BoardAccess.SignedIn, sessions.check(board))

    val signIn = server.takeRequest()
    assertEquals("POST", signIn.method)
    assertEquals("/v1/local/session", signIn.url.encodedPath)
    assertEquals("""{"password":"s3cretpw"}""", signIn.body?.utf8())
    assertEquals("1", signIn.headers["X-Helios-Request"])
    val check = server.takeRequest()
    assertEquals("GET", check.method)
    assertEquals("helios-session=abc", check.headers["Cookie"])
    assertEquals("s3cretpw", passwords.password("pocket"))
  }

  @Test
  fun signIn_refused_isNotSaved() = runTest {
    answer(401)

    assertEquals(BoardAccess.WrongPassword, sessions().signIn(board, "nope"))
    assertNull(passwords.password("pocket"))
  }

  @Test
  fun signIn_mapsTheBoardsOtherAnswers() = runTest {
    answer(429, "Retry-After" to "4")
    answer(429)
    answer(500)
    val sessions = sessions()

    assertEquals(BoardAccess.Wait(4), sessions.signIn(board, "a"))
    assertEquals(BoardAccess.Wait(null), sessions.signIn(board, "a"))
    assertEquals(BoardAccess.Failed(500), sessions.signIn(board, "a"))
  }

  @Test
  fun signIn_boardGone_isUnreachable() = runTest {
    server.close()

    assertEquals(BoardAccess.Unreachable, sessions().signIn(board, "a"))
  }

  @Test
  fun check_withoutAPassword() = runTest {
    assertEquals(BoardAccess.NoPassword, sessions().check(board))
    assertEquals(0, server.requestCount)
  }

  @Test
  fun check_expiredSession_signsInWithTheSavedPassword() = runTest {
    passwords.save("pocket", "s3cretpw")
    answer(401)
    answer(204)

    assertEquals(BoardAccess.SignedIn, sessions().check(board))

    server.takeRequest()
    assertEquals("""{"password":"s3cretpw"}""", server.takeRequest().body?.utf8())
  }

  private fun TestScope.apiCall(): Int {
    known.remember(listOf(board))
    val request = okhttp3.Request.Builder().url(server.url("/v1/control/devices")).build()
    return sessions().client.newCall(request).execute().use { it.code }
  }

  @Test
  fun apiCall_withoutASession_signsInAgainAndRetries() = runTest {
    passwords.save("pocket", "s3cretpw")
    answer(401)
    answer(204, "Set-Cookie" to "helios-session=new; Path=/; Max-Age=600")
    answer(200)

    assertEquals(200, apiCall())

    assertEquals("/v1/control/devices", server.takeRequest().url.encodedPath)
    val signIn = server.takeRequest()
    assertEquals("/v1/local/session", signIn.url.encodedPath)
    assertEquals("""{"password":"s3cretpw"}""", signIn.body?.utf8())
    assertEquals("1", signIn.headers["X-Helios-Request"])
    assertEquals("helios-session=new", server.takeRequest().headers["Cookie"])
  }

  @Test
  fun apiCall_signInRefused_answersWithTheRefusal() = runTest {
    passwords.save("pocket", "changed")
    answer(401)
    answer(429)

    assertEquals(429, apiCall())
    assertEquals(2, server.requestCount)
  }

  @Test
  fun apiCall_withoutAPassword_keepsThe401() = runTest {
    answer(401)

    assertEquals(401, apiCall())
    assertEquals(1, server.requestCount)
  }

  @Test
  fun forget_dropsThePassword() = runTest {
    passwords.save("pocket", "a")

    sessions().forget(board)

    assertNull(passwords.password("pocket"))
  }

  @Test
  fun sessionCookies_replaceByNameAndDropExpired() {
    val cookies = SessionCookies()
    val url = okhttp3.HttpUrl.Builder().scheme("http").host("helios-pocket.local").build()
    fun cookie(value: String, maxAge: Long) =
      okhttp3.Cookie.parse(url, "helios-session=$value; Path=/; Max-Age=$maxAge")!!

    cookies.saveFromResponse(url, listOf(cookie("a", 600)))
    cookies.saveFromResponse(url, listOf(cookie("b", 600)))
    assertEquals(listOf("b"), cookies.loadForRequest(url).map { it.value })

    // The board's sign-out sets Max-Age=0.
    cookies.saveFromResponse(url, listOf(cookie("", 0)))
    assertEquals(emptyList<String>(), cookies.loadForRequest(url).map { it.value })
  }

  @Test
  fun localDns_prefersWhatDiscoveryFound() {
    val found = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 5, 31))
    val fallback = Dns { listOf(InetAddress.getLoopbackAddress()) }
    known.remember(
      listOf(
        LocalBoard("pocket", "helios-pocket.local", 8080, listOf(found)),
        LocalBoard("gone", "helios-gone.local", 8080, emptyList()),
      ),
    )
    val dns = LocalDns(known, fallback)

    assertEquals(listOf(found), dns.lookup("helios-pocket.local"))
    assertEquals(listOf(InetAddress.getLoopbackAddress()), dns.lookup("helios-gone.local"))
  }
}
