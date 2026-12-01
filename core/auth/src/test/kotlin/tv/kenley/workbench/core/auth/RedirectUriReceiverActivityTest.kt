package tv.kenley.workbench.core.auth

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.openid.appauth.RedirectUriReceiverActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

@RunWith(AndroidJUnit4::class)
class RedirectUriReceiverActivityTest {
  @Test
  fun redirect_startsWithAnAppCompatTheme() {
    val redirect =
      Intent(Intent.ACTION_VIEW, Uri.parse("tv.kenley.workbench:/oauth2redirect?code=c&state=s"))

    Robolectric.buildActivity(RedirectUriReceiverActivity::class.java, redirect).use { controller ->
      controller.create()
      assertTrue(controller.get().isFinishing)
    }
  }
}
