package tv.kenley.workbench.core.local

import java.io.IOException
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** Where Workbench stands with a board's console. */
sealed interface BoardAccess {
  /** No password saved for it yet. */
  data object NoPassword : BoardAccess

  data object SignedIn : BoardAccess

  /** The board refused the password: it was mistyped, or the board's has changed. */
  data object WrongPassword : BoardAccess

  /** Too many wrong passwords from this phone; try again after [seconds], if the board said. */
  data class Wait(val seconds: Long?) : BoardAccess

  /** The board didn't answer. */
  data object Unreachable : BoardAccess

  /** The board answered with an unexpected HTTP [status]. */
  data class Failed(val status: Int) : BoardAccess
}

private const val SESSION_PATH = "/v1/local/session"
private const val HTTP_OK = 200
private const val HTTP_NO_CONTENT = 204
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_TOO_MANY_REQUESTS = 429
private val TIMEOUT: Duration = Duration.ofSeconds(10)
private val JSON = "application/json".toMediaType()

/** Signs in to boards' consoles (Helios LLD 13, section 4). */
interface BoardSessions {
  /** Signs in to [board] with [password], and saves it if the board accepts it. */
  suspend fun signIn(board: LocalBoard, password: String): BoardAccess

  /**
   * Whether this phone has a live session with [board], signing in with its saved password if not.
   */
  suspend fun check(board: LocalBoard): BoardAccess

  /** Forgets [board]'s password. Its session on the board simply expires. */
  suspend fun forget(board: LocalBoard)
}

/**
 * [BoardSessions] over HTTP, keeping the boards' session cookies for this process. A password is
 * saved only once the board has accepted it.
 */
@Singleton
internal class HttpBoardSessions
internal constructor(
  known: KnownBoards,
  private val passwords: BoardPasswords,
  private val ioDispatcher: CoroutineDispatcher,
) : BoardSessions {
  @Inject
  constructor(
    known: KnownBoards,
    passwords: BoardPasswords,
  ) : this(known, passwords, Dispatchers.IO)

  /**
   * For calls to boards: their `.local` names, the session cookies and the console's header. A call
   * the board refuses for want of a session signs in again with the saved password, once.
   */
  val client: OkHttpClient =
    OkHttpClient.Builder()
      .dns(LocalDns(known))
      .cookieJar(SessionCookies())
      // First, so its sign-in passes through the console's header too.
      .addInterceptor(SignInAgain(known, passwords))
      .addInterceptor(ConsoleHeader)
      .callTimeout(TIMEOUT)
      .build()

  override suspend fun signIn(board: LocalBoard, password: String): BoardAccess {
    val access = call(sessionRequest(board.url(SESSION_PATH), password))
    if (access == BoardAccess.SignedIn) passwords.save(board.name, password)
    return access
  }

  override suspend fun check(board: LocalBoard): BoardAccess {
    val password = passwords.password(board.name) ?: return BoardAccess.NoPassword
    val live = call(Request.Builder().url(board.url(SESSION_PATH)).get().build())
    return if (live == BoardAccess.WrongPassword) signIn(board, password) else live
  }

  override suspend fun forget(board: LocalBoard) {
    passwords.forget(board.name)
  }

  private suspend fun call(request: Request): BoardAccess =
    withContext(ioDispatcher) {
      try {
        client.newCall(request).execute().use { it.access() }
      } catch (expected: IOException) {
        BoardAccess.Unreachable
      }
    }
}

private fun LocalBoard.url(path: String) = baseUrl() + path

/** Where the board serves its console and Control API: `http://<host>:<port>`. */
internal fun LocalBoard.baseUrl() = "http://$host:$port"

private fun sessionRequest(url: String, password: String): Request {
  val body = buildJsonObject { put("password", password) }.toString().toRequestBody(JSON)
  return Request.Builder().url(url).post(body).build()
}

private fun Response.access(): BoardAccess =
  when (code) {
    HTTP_OK,
    HTTP_NO_CONTENT -> BoardAccess.SignedIn
    HTTP_UNAUTHORIZED -> BoardAccess.WrongPassword
    HTTP_TOO_MANY_REQUESTS -> BoardAccess.Wait(header("Retry-After")?.toLongOrNull())
    else -> BoardAccess.Failed(code)
  }

/** Every request says it's the console's own; the board refuses writes without it. */
private object ConsoleHeader : Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response =
    chain.proceed(chain.request().newBuilder().header("X-Helios-Request", "1").build())
}

/**
 * After a 401 from anything but the session itself, signs in to the board with its saved password
 * and tries once more. Sessions end after 12 idle hours or when the board restarts (Helios LLD 13,
 * section 4). OkHttp calls this on its own threads, so blocking on the password is fine.
 */
private class SignInAgain(private val known: KnownBoards, private val passwords: BoardPasswords) :
  Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    val response = chain.proceed(request)
    val password =
      response
        .takeIf { it.code == HTTP_UNAUTHORIZED && request.url.encodedPath != SESSION_PATH }
        ?.let { savedPassword(request.url.host) }
    return if (password == null) response else signInAndRetry(chain, response, password)
  }

  private fun signInAndRetry(
    chain: Interceptor.Chain,
    refused: Response,
    password: String,
  ): Response {
    val request = chain.request()
    refused.close()
    val session = request.url.newBuilder().encodedPath(SESSION_PATH).query(null).build()
    val signIn = chain.proceed(sessionRequest(session.toString(), password))
    if (signIn.access() != BoardAccess.SignedIn) return signIn
    signIn.close()
    return chain.proceed(request)
  }

  private fun savedPassword(host: String): String? =
    known.byHost(host)?.let { board -> runBlocking { passwords.password(board.name) } }
}

/** Session cookies, by host, for this process only: the board forgets sessions on restart too. */
internal class SessionCookies : CookieJar {
  private val cookies = ConcurrentHashMap<String, List<Cookie>>()

  override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
    val kept =
      this.cookies[url.host].orEmpty().filter { old -> cookies.none { it.name == old.name } }
    this.cookies[url.host] = (kept + cookies).filter { it.expiresAt > System.currentTimeMillis() }
  }

  override fun loadForRequest(url: HttpUrl): List<Cookie> =
    cookies[url.host].orEmpty().filter {
      it.expiresAt > System.currentTimeMillis() && it.matches(url)
    }
}
