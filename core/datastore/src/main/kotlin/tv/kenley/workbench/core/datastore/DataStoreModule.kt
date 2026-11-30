package tv.kenley.workbench.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** File name of the app's one Preferences DataStore, under `files/datastore/`. */
const val PREFERENCES_FILE_NAME = "workbench"

/**
 * Provides the app's Preferences DataStore. Every feature shares it and namespaces its keys, for
 * example `tool.sample.counter`.
 */
@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
  @Provides
  @Singleton
  fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create {
      context.preferencesDataStoreFile(PREFERENCES_FILE_NAME)
    }
}
