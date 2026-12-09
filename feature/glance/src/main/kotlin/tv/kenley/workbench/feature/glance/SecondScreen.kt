package tv.kenley.workbench.feature.glance

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow

/** The screens attached to this device (Workbench LLD 1, section 8.2). */
interface DisplayRepository {
  /** The ID of a second built-in screen, or null, as screens come and go. */
  val secondScreen: Flow<Int?>
}

/** What's known about one display, enough to tell a built-in screen from a cast or virtual one. */
data class DisplayInfo(val id: Int, val secure: Boolean, val private: Boolean)

/**
 * The first display that's a second built-in screen: not the default one, not private to an app
 * (virtual displays), and secure. Built-in panels are secure; casts and recordings aren't.
 */
internal fun secondScreen(displays: List<DisplayInfo>): Int? =
  displays.firstOrNull { it.id != Display.DEFAULT_DISPLAY && it.secure && !it.private }?.id

/** [DisplayRepository] over [DisplayManager]. */
@Singleton
internal class AndroidDisplays @Inject constructor(@ApplicationContext context: Context) :
  DisplayRepository {
  private val manager = context.getSystemService(DisplayManager::class.java)

  override val secondScreen: Flow<Int?> = callbackFlow {
    // Dropped only once the flow is closed.
    val update = {
      val _ = trySend(secondScreen(manager.displays.map { it.info() }))
    }
    val listener =
      object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
          update()
        }

        override fun onDisplayRemoved(displayId: Int) {
          update()
        }

        override fun onDisplayChanged(displayId: Int) = Unit
      }
    update()
    manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
    awaitClose { manager.unregisterDisplayListener(listener) }
  }
    .distinctUntilChanged()
}

private fun Display.info() =
  DisplayInfo(
    id = displayId,
    secure = flags and Display.FLAG_SECURE != 0,
    private = flags and Display.FLAG_PRIVATE != 0,
  )

/**
 * Between the glance activity and the main one: whether the glance activity is showing, and the
 * screens a tap on it asks the main activity to open.
 */
@Singleton
class GlanceWindows @Inject constructor() {
  private val running = MutableStateFlow(false)
  private val opens = Channel<NavKey>(Channel.BUFFERED)

  /** Whether the glance activity is showing on a second screen. */
  val showing: StateFlow<Boolean> = running.asStateFlow()

  /** Screens to open in the main activity, each once. */
  val toOpen: Flow<NavKey> = opens.receiveAsFlow()

  internal fun shown(showing: Boolean) {
    running.value = showing
  }

  internal fun open(key: NavKey) {
    opens.trySend(key)
  }
}
