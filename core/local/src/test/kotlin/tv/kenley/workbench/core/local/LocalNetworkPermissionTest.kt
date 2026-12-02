package tv.kenley.workbench.core.local

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class LocalNetworkPermissionTest {
  private val app = ApplicationProvider.getApplicationContext<Application>()

  @Test
  fun beforeAndroid17_noPermissionIsNeeded() {
    assertFalse(needsLocalNetworkPermission(app, sdk = 36))
    // Robolectric runs these tests as Android 16.
    assertFalse(needsLocalNetworkPermission(app))
  }

  @Test
  fun fromAndroid17_untilItsGranted() {
    assertTrue(needsLocalNetworkPermission(app, sdk = 37))

    shadowOf(app).grantPermissions(LOCAL_NETWORK_PERMISSION)

    assertFalse(needsLocalNetworkPermission(app, sdk = 37))
  }
}
