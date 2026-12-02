package tv.kenley.workbench.core.auth

import android.util.Log
import javax.inject.Inject
import net.openid.appauth.AuthorizationException

/** Follow at most this many causes, in case a chain loops. */
private const val MAX_CAUSES = 5

/**
 * Logs for diagnosing problems on a device (HLD 11). Never pass tokens, claims, codes from a
 * redirect, or anything else personal: messages go to logcat, which other tools can read.
 */
fun interface DiagnosticLog {
  fun warn(tag: String, message: String)
}

internal class LogcatDiagnosticLog @Inject constructor() : DiagnosticLog {
  override fun warn(tag: String, message: String) {
    Log.w(tag, message)
  }
}

/**
 * What went wrong, safe to log: the exception classes along [error]'s causes, plus AppAuth's error
 * type and code (for example `type=0, code=9` for an ID token that failed validation). Messages are
 * left out, since they can quote server answers.
 */
internal fun describeFailure(error: Throwable): String =
  generateSequence(error) { it.cause?.takeIf { cause -> cause !== it } }
    .take(MAX_CAUSES)
    .joinToString(" <- ") {
      if (it is AuthorizationException) {
        "AuthorizationException(type=${it.type}, code=${it.code})"
      } else {
        it.javaClass.simpleName
      }
    }
