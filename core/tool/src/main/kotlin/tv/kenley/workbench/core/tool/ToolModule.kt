package tv.kenley.workbench.core.tool

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

/** Declares the tool set, so the app still builds and runs with no tool modules. */
@Module
@InstallIn(SingletonComponent::class)
interface ToolModule {
  @Multibinds fun tools(): Set<Tool>
}
