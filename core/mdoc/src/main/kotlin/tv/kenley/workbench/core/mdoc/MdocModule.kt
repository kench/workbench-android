package tv.kenley.workbench.core.mdoc

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface MdocModule {
  @Binds fun mdlReader(reader: MultipazMdlReader): MdlReader
}
