package tv.kenley.workbench.core.data

import androidx.room.Database
import androidx.room.RoomDatabase

/** The cache (LLD 2, section 8.2). Backups leave it out: it belongs to whoever is signed in. */
@Database(entities = [DeviceEntity::class, SyncStateEntity::class], version = 1)
internal abstract class WorkbenchDatabase : RoomDatabase() {
  abstract fun heliosDao(): HeliosDao
}

internal const val DATABASE_NAME = "workbench.db"
