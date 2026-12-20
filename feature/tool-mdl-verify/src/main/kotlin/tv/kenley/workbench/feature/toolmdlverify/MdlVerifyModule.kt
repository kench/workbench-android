package tv.kenley.workbench.feature.toolmdlverify

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import tv.kenley.workbench.core.tool.Tool

@Module
@InstallIn(SingletonComponent::class)
interface MdlVerifyModule {
  @Binds @IntoSet fun mdlVerifyTool(tool: MdlVerifyTool): Tool
}
