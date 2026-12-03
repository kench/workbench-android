package tv.kenley.workbench.feature.glance

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal interface GlanceModule {
  @Binds fun displays(displays: AndroidDisplays): DisplayRepository
}
