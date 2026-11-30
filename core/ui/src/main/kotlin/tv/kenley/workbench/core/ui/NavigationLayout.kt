package tv.kenley.workbench.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

/** Which navigation chrome the app shows (Workbench LLD 1, section 7.3). */
enum class NavigationLayout {
  /** Bottom navigation bar: compact width with enough height for it. */
  BAR,

  /** Navigation rail: wider windows, and short landscape windows such as the Ayn Thor. */
  RAIL,
}

/** Material's lower bound for a medium width window, in dp. */
const val MEDIUM_WIDTH_DP = 600f

/** Material's lower bound for a medium height window, in dp. */
const val MEDIUM_HEIGHT_DP = 480f

/**
 * Picks the navigation chrome for a window of [widthDp] by [heightDp]. A bottom bar only fits a
 * compact width window that isn't also short. Everything else gets a rail, which keeps vertical
 * space on short screens.
 */
fun navigationLayoutFor(widthDp: Float, heightDp: Float): NavigationLayout =
  if (widthDp < MEDIUM_WIDTH_DP && heightDp >= MEDIUM_HEIGHT_DP) {
    NavigationLayout.BAR
  } else {
    NavigationLayout.RAIL
  }

/** The navigation chrome for the current window. Recomposes when the window is resized. */
@Composable
fun currentNavigationLayout(): NavigationLayout {
  val size = LocalWindowInfo.current.containerSize
  val density = LocalDensity.current
  return with(density) { navigationLayoutFor(size.width.toDp().value, size.height.toDp().value) }
}
