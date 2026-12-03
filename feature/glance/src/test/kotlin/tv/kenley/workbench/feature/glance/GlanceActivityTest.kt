package tv.kenley.workbench.feature.glance

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tv.kenley.workbench.core.datastore.GlanceSettings

@HiltAndroidTest
@UninstallModules(GlanceModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class GlanceActivityTest {
  @get:Rule val hiltRule = HiltAndroidRule(this)

  @Inject lateinit var settings: GlanceSettings
  @Inject lateinit var windows: GlanceWindows
  @Inject lateinit var displays: DisplayRepository

  @Before
  fun inject() {
    hiltRule.inject()
  }

  @Test
  fun staysWhileWanted_andFinishesWhenTurnedOff() {
    runBlocking { settings.setOnSecondScreen(true) }
    (displays as FakeDisplays).secondScreen.value = 0
    val scenario = ActivityScenario.launch(GlanceActivity::class.java)
    shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals(Lifecycle.State.RESUMED, scenario.state)
    assertTrue(windows.showing.value)

    var activity: GlanceActivity? = null
    scenario.onActivity { activity = it }
    runBlocking { settings.setOnSecondScreen(false) }
    waitFor { activity?.isFinishing == true }
    scenario.close()
    assertFalse(windows.showing.value)
  }

  @Test
  fun finishesWhenItsScreenGoesAway() {
    runBlocking { settings.setOnSecondScreen(true) }
    (displays as FakeDisplays).secondScreen.value = 0
    val scenario = ActivityScenario.launch(GlanceActivity::class.java)
    var activity: GlanceActivity? = null
    scenario.onActivity { activity = it }

    (displays as FakeDisplays).secondScreen.value = null
    waitFor { activity?.isFinishing == true }
  }

  private fun waitFor(done: () -> Boolean) {
    repeat(50) {
      shadowOf(android.os.Looper.getMainLooper()).idle()
      if (done()) return
      Thread.sleep(20)
    }
    assertTrue(done())
  }

  @Module
  @InstallIn(SingletonComponent::class)
  object FakeDisplaysModule {
    @Provides @Singleton fun displays(): DisplayRepository = FakeDisplays()
  }
}
