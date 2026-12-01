package tv.kenley.workbench.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface HeliosDao {
  @Query("SELECT * FROM helios_device ORDER BY thing_name") fun devices(): Flow<List<DeviceEntity>>

  @Query("SELECT * FROM sync_state WHERE `key` = :key")
  fun syncState(key: String): Flow<SyncStateEntity?>

  @Query("SELECT * FROM sync_state WHERE `key` = :key")
  suspend fun currentSyncState(key: String): SyncStateEntity?

  @Upsert suspend fun upsertSyncState(state: SyncStateEntity)

  @Insert suspend fun insertDevices(devices: List<DeviceEntity>)

  @Query("DELETE FROM helios_device") suspend fun deleteDevices()

  @Query("DELETE FROM sync_state") suspend fun deleteSyncStates()

  /** Replaces every cached device, so devices gone from the API go from the cache too. */
  @Transaction
  suspend fun replaceDevices(devices: List<DeviceEntity>, state: SyncStateEntity) {
    deleteDevices()
    insertDevices(devices)
    upsertSyncState(state)
  }

  @Transaction
  suspend fun clear() {
    deleteDevices()
    deleteSyncStates()
  }
}
