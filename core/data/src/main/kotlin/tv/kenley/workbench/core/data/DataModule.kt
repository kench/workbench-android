package tv.kenley.workbench.core.data

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import javax.inject.Singleton
import tv.kenley.workbench.core.auth.SignOutListener

@Module
@InstallIn(SingletonComponent::class)
internal interface DataBindings {
  @Binds fun deviceRepository(repository: CachedDeviceRepository): DeviceRepository

  @Binds
  fun deviceDetailRepository(repository: CachedDeviceDetailRepository): DeviceDetailRepository

  @Binds @IntoSet fun clearOnSignOut(listener: ClearCacheOnSignOut): SignOutListener

  @Multibinds fun cacheListeners(): Set<CacheListener>
}

@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
  @Provides
  @Singleton
  fun database(@ApplicationContext context: Context): WorkbenchDatabase =
    Room.databaseBuilder(context, WorkbenchDatabase::class.java, DATABASE_NAME).build()

  @Provides fun heliosDao(database: WorkbenchDatabase): HeliosDao = database.heliosDao()
}
