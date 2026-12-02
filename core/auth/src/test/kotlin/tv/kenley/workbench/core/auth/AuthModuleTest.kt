package tv.kenley.workbench.core.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthModuleTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Test
  fun providesTheWorkbenchClient() {
    assertEquals(IdentityConfig.Workbench, AuthModule.identityConfig())
    assertTrue(AuthModule.clock().instant().epochSecond > 0)
    AuthModule.authScope().cancel()
    assertTrue(AuthModule.oidcClient(context, IdentityConfig.Workbench) is AppAuthOidcClient)
    assertTrue(AuthModule.tokenStore(context) { error("not used") } is EncryptedFileTokenStore)
  }
}
