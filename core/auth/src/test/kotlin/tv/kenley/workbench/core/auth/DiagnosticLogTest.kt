package tv.kenley.workbench.core.auth

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import net.openid.appauth.AuthorizationException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog

@RunWith(AndroidJUnit4::class)
class DiagnosticLogTest {
  @Test
  fun describeFailure_namesTheCausesAndAppAuthsCode() {
    val error =
      IOException(
        "Token request failed: secret-looking text",
        AuthorizationException.GeneralErrors.ID_TOKEN_VALIDATION_ERROR,
      )

    assertEquals(
      "IOException <- AuthorizationException(type=0, code=9)",
      describeFailure(error),
    )
  }

  @Test
  fun describeFailure_stopsOnALoopingChain() {
    val first = IllegalStateException()
    val second = IOException(first)
    first.initCause(second)

    assertEquals(
      "IOException <- IllegalStateException <- IOException <- IllegalStateException <- IOException",
      describeFailure(second),
    )
  }

  @Test
  fun logcat_writesAWarning() {
    LogcatDiagnosticLog().warn("WorkbenchAuth", "Sign-in didn't finish: IOException")

    val entry = ShadowLog.getLogsForTag("WorkbenchAuth").single()
    assertEquals(android.util.Log.WARN, entry.type)
    assertEquals("Sign-in didn't finish: IOException", entry.msg)
  }
}
