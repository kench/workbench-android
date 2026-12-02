package tv.kenley.workbench.feature.dashboard

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardNavigationTest {
  @Test
  fun dashboardEntries_handleTheDashboardAndDeviceKeys() {
    val entries = entryProvider<NavKey> { dashboardEntries(navigate = {}) }

    assertEquals(DashboardKey.toString(), entries(DashboardKey).contentKey.toString())
    val detail = DeviceDetailKey("d-1")
    assertEquals(detail.toString(), entries(detail).contentKey.toString())
  }
}
