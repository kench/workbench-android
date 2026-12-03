package tv.kenley.workbench.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject
import tv.kenley.workbench.core.data.CacheListener

class CardWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget = CardWidget()
}

class OverviewWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget = OverviewWidget()
}

/**
 * Redraws every widget when the cache changes (LLD 3, section 6.2). It's the widgets' only
 * schedule: they have no update period of their own.
 */
class WidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) :
  CacheListener {
  override suspend fun cacheChanged() {
    CardWidget().updateAll(context)
    OverviewWidget().updateAll(context)
  }
}

@Module
@InstallIn(SingletonComponent::class)
internal interface WidgetModule {
  @Binds @IntoSet fun updater(updater: WidgetUpdater): CacheListener
}
