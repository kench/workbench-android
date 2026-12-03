package tv.kenley.workbench.feature.glance

import android.app.Activity
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.datastore.GlanceSettings
import tv.kenley.workbench.core.ui.theme.WorkbenchTheme

/**
 * The glance screen on its own, on a second screen such as the Ayn Thor's (Workbench LLD 1, section
 * 8.2). A tap opens the card's screen in the main activity, on the main screen. It finishes when
 * its screen goes away or the setting is turned off.
 */
@AndroidEntryPoint
class GlanceActivity : ComponentActivity() {
  @Inject lateinit var windows: GlanceWindows
  @Inject lateinit var settings: GlanceSettings
  @Inject lateinit var displays: DisplayRepository

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    windows.shown(true)
    setContent { WorkbenchTheme { GlanceRoute(onOpen = ::openOnMainScreen, unfoldHint = false) } }
    lifecycleScope.launch {
      val mine = displayId()
      combine(settings.onSecondScreen, displays.secondScreen) { on, screen ->
          on && screen == mine
        }
        .first { wanted -> !wanted }
      finish()
    }
  }

  /** The screen this activity is on; the main screen if its context can't say. */
  private fun displayId(): Int =
    try {
      display.displayId
    } catch (expected: UnsupportedOperationException) {
      Display.DEFAULT_DISPLAY
    }

  override fun onDestroy() {
    windows.shown(false)
    super.onDestroy()
  }

  private fun openOnMainScreen(key: NavKey) {
    windows.open(key)
    val main = packageManager.getLaunchIntentForPackage(packageName) ?: return
    main.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
    startOn(main, Display.DEFAULT_DISPLAY)
  }
}

/**
 * Keeps the glance activity on the second screen while the main activity is started (Workbench LLD
 * 1, section 8.2): it launches it when the setting is on and a second built-in screen is there, and
 * again when that screen comes back.
 */
class GlanceLauncher
@Inject
constructor(
  private val settings: GlanceSettings,
  private val displays: DisplayRepository,
  private val windows: GlanceWindows,
) {
  /** Launches the glance activity from [activity] whenever it's wanted. Collect while started. */
  suspend fun keepShowing(activity: Activity) {
    combine(settings.onSecondScreen, displays.secondScreen, windows.showing, ::screenToShowOn)
      .collect { screen ->
        if (screen != null) activity.startOn(Intent(activity, GlanceActivity::class.java), screen)
      }
  }
}

/** The screen to launch the glance activity on now, if any. */
internal fun screenToShowOn(on: Boolean, secondScreen: Int?, showing: Boolean): Int? =
  secondScreen.takeIf {
    on && !showing
  }

/** Starts [intent] on display [displayId]. A screen that refuses it is left alone. */
private fun Activity.startOn(intent: Intent, displayId: Int) {
  val options = ActivityOptions.makeBasic().setLaunchDisplayId(displayId)
  try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options.toBundle())
  } catch (expected: SecurityException) {
    // The display doesn't accept this app's activities.
  } catch (expected: ActivityNotFoundException) {
    // Not installed in this build.
  }
}
