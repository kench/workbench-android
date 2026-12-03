package tv.kenley.workbench.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import kotlin.math.max
import kotlin.math.min

/**
 * A glance window is smaller than this in both directions, in dp (Workbench LLD 1, section 7.1).
 */
const val GLANCE_MAX_DP = 480f

/** ...and closer to square than this. */
const val GLANCE_MAX_ASPECT = 1.3f

/**
 * Whether a window of [widthDp] by [heightDp] is a glance surface: small and nearly square, like
 * the razr's cover screen (about 469 by 474dp).
 */
fun isGlanceWindow(widthDp: Float, heightDp: Float): Boolean =
  widthDp < GLANCE_MAX_DP &&
    heightDp < GLANCE_MAX_DP &&
    min(widthDp, heightDp) > 0f &&
    max(widthDp, heightDp) / min(widthDp, heightDp) < GLANCE_MAX_ASPECT

/** Whether the current window is a glance surface. Recomposes when the window changes. */
@Composable
fun currentWindowIsGlance(): Boolean {
  val size = LocalWindowInfo.current.containerSize
  return with(LocalDensity.current) {
    isGlanceWindow(size.width.toDp().value, size.height.toDp().value)
  }
}
