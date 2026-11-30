package tv.kenley.workbench.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** One case per screen in Workbench LLD 1, section 7.2 (sizes are estimates until measured). */
class NavigationLayoutTest {
  @Test
  fun razrInnerPortrait_usesBar() {
    assertEquals(NavigationLayout.BAR, navigationLayoutFor(widthDp = 412f, heightDp = 1000f))
  }

  @Test
  fun hibyM500_usesBar() {
    assertEquals(NavigationLayout.BAR, navigationLayoutFor(widthDp = 360f, heightDp = 640f))
  }

  @Test
  fun razrHalfOpen_usesBar() {
    assertEquals(NavigationLayout.BAR, navigationLayoutFor(widthDp = 412f, heightDp = 480f))
  }

  @Test
  fun thorLandscape_usesRail() {
    assertEquals(NavigationLayout.RAIL, navigationLayoutFor(widthDp = 914f, heightDp = 411f))
  }

  @Test
  fun questPanel_usesRail() {
    assertEquals(NavigationLayout.RAIL, navigationLayoutFor(widthDp = 1024f, heightDp = 640f))
  }

  @Test
  fun mediumWidth_usesRail() {
    assertEquals(NavigationLayout.RAIL, navigationLayoutFor(widthDp = 600f, heightDp = 900f))
  }

  @Test
  fun compactAndShort_usesRail() {
    assertEquals(NavigationLayout.RAIL, navigationLayoutFor(widthDp = 400f, heightDp = 479f))
  }
}
