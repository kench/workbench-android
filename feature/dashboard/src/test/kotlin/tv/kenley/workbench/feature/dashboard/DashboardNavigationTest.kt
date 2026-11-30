package tv.kenley.workbench.feature.dashboard

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardNavigationTest {
  @Test
  fun dashboardEntries_handleTheDashboardKey() {
    val entry = entryProvider<NavKey> { dashboardEntries() }(DashboardKey)

    assertEquals(DashboardKey.toString(), entry.contentKey.toString())
  }
}
