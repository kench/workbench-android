package tv.kenley.workbench.feature.toolsample

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import tv.kenley.workbench.core.tool.Tool

@Module
@InstallIn(SingletonComponent::class)
interface SampleToolModule {
  @Binds @IntoSet fun counterTool(tool: CounterTool): Tool
}
