package tv.kenley.workbench.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tv.kenley.workbench.core.card.CardSize
import tv.kenley.workbench.core.card.CardType

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class CardWidgetConfigureActivityTest {
  @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
  @get:Rule(order = 1) val composeTestRule = createEmptyComposeRule()

  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Before
  fun startWorkManager() {
    // Glance runs widget sessions as WorkManager work.
    WorkManagerTestInitHelper.initializeTestWorkManager(
      context,
      Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
    )
  }

  @Test
  fun withoutAWidget_finishesCancelled() {
    val scenario = ActivityScenario.launchActivityForResult(CardWidgetConfigureActivity::class.java)

    assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
  }

  @Test
  fun pickingACard_keepsItInTheWidgetAndDrawsIt() {
    // A widget bound to Workbench's card widget, as the launcher leaves it before configuring.
    val widgetId = 7
    shadowOf(AppWidgetManager.getInstance(context))
      .addBoundWidget(
        widgetId,
        AppWidgetProviderInfo().apply {
          provider = ComponentName(context, CardWidgetReceiver::class.java)
        },
      )
    val intent =
      Intent(context, CardWidgetConfigureActivity::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    val scenario = ActivityScenario.launchActivityForResult<CardWidgetConfigureActivity>(intent)

    composeTestRule.waitUntil(5_000) {
      composeTestRule
        .onAllNodesWithText("pocket", substring = true)
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    var activity: Activity? = null
    scenario.onActivity { activity = it }
    composeTestRule.onNodeWithText("pocket", substring = true).performClick()

    // Saving the choice and drawing the widget happen off the main thread.
    repeat(100) {
      if (activity?.isFinishing != true) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(50)
      }
    }
    assertTrue(activity?.isFinishing == true)
    assertEquals(Activity.RESULT_OK, scenario.result.resultCode)
    val state = runBlocking {
      val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(widgetId)
      CardWidget().getAppWidgetState<Preferences>(context, glanceId)
    }
    val card = CardWidget().card(state)
    assertEquals("test.lines", card?.typeId)
    assertEquals(CardSize.Small, card?.size)
    assertTrue(card?.label == "pocket")
  }

  @Module
  @InstallIn(SingletonComponent::class)
  object TestCards {
    @Provides @IntoSet fun lines(): CardType<*> = LinesCard()
  }
}
