package tv.kenley.workbench.feature.glance

import androidx.activity.ComponentActivity
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import tv.kenley.workbench.core.datastore.GlanceSettings

/** Screens for tests: [secondScreen] is what's attached. */
class FakeDisplays(initial: Int? = null) : DisplayRepository {
  override val secondScreen = MutableStateFlow(initial)
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SecondScreenTest {
  @get:Rule val folder = TemporaryFolder()

  @Test
  fun secondScreen_isABuiltInOneThatIsntTheMainScreen() {
    assertNull(secondScreen(listOf(DisplayInfo(0, secure = true, private = false))))
    assertEquals(
      3,
      secondScreen(
        listOf(
          DisplayInfo(0, secure = true, private = false),
          // A cast and an app's virtual display.
          DisplayInfo(1, secure = false, private = false),
          DisplayInfo(2, secure = true, private = true),
          DisplayInfo(3, secure = true, private = false),
        ),
      ),
    )
  }

  @Test
  fun showsOnTheSecondScreen_onlyWhenWantedAndNotAlreadyThere() {
    assertEquals(4, screenToShowOn(on = true, secondScreen = 4, showing = false))
    assertNull(screenToShowOn(on = false, secondScreen = 4, showing = false))
    assertNull(screenToShowOn(on = true, secondScreen = null, showing = false))
    assertNull(screenToShowOn(on = true, secondScreen = 4, showing = true))
  }

  @Test
  fun windows_passOpensAlongOnce() = runTest {
    val windows = GlanceWindows()
    assertFalse(windows.showing.value)
    windows.shown(true)
    assertTrue(windows.showing.value)

    windows.open(Key)
    assertEquals(Key, windows.toOpen.first())
  }

  @Test
  fun launcher_startsTheGlanceActivityWhenTheScreenAppears() = runTest {
    val settings =
      GlanceSettings(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
          File(folder.root, "test.preferences_pb")
        },
      )
    val displays = FakeDisplays()
    val windows = GlanceWindows()
    val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    val launcher = GlanceLauncher(settings, displays, windows)
    backgroundScope.launch { launcher.keepShowing(activity) }

    settings.setOnSecondScreen(true)
    settings.onSecondScreen.first { it }
    runCurrent()
    assertNull(shadowOf(activity).nextStartedActivity)

    displays.secondScreen.value = 2
    settings.onSecondScreen.first { it }
    runCurrent()
    val started = shadowOf(activity).nextStartedActivity
    assertEquals(GlanceActivity::class.java.name, started.component?.className)
  }

  private object Key : NavKey
}
