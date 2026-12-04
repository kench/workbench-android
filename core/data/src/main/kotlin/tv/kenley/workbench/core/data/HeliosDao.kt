package tv.kenley.workbench.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// One DAO for the Helios cache, so its transactions can span every table.
@Suppress("TooManyFunctions")
@Dao
internal interface HeliosDao {
  /** The devices in the order people see them: by name, or thing name when there's none. */
  @Query("SELECT * FROM helios_device ORDER BY COALESCE(name, thing_name) COLLATE NOCASE")
  fun devices(): Flow<List<DeviceEntity>>

  @Query("SELECT * FROM sync_state WHERE `key` = :key")
  fun syncState(key: String): Flow<SyncStateEntity?>

  @Query("SELECT * FROM sync_state WHERE `key` = :key")
  suspend fun currentSyncState(key: String): SyncStateEntity?

  @Upsert suspend fun upsertSyncState(state: SyncStateEntity)

  @Insert suspend fun insertDevices(devices: List<DeviceEntity>)

  @Query("DELETE FROM helios_device") suspend fun deleteDevices()

  @Query("DELETE FROM sync_state") suspend fun deleteSyncStates()

  @Query("SELECT * FROM helios_device_report WHERE device_id = :deviceId AND kind = :kind")
  fun report(deviceId: String, kind: String): Flow<ReportEntity?>

  @Query("SELECT * FROM helios_device_report WHERE device_id = :deviceId AND kind = :kind")
  suspend fun currentReport(deviceId: String, kind: String): ReportEntity?

  @Upsert suspend fun upsertReport(report: ReportEntity)

  @Query("DELETE FROM helios_device_report WHERE device_id NOT IN (:deviceIds)")
  suspend fun deleteReportsExcept(deviceIds: List<String>)

  @Query("DELETE FROM helios_device_report") suspend fun deleteReports()

  /**
   * Replaces every cached device, so devices gone from the API go from the cache too, with their
   * reports.
   */
  @Transaction
  suspend fun replaceDevices(devices: List<DeviceEntity>, state: SyncStateEntity) {
    deleteDevices()
    insertDevices(devices)
    deleteReportsExcept(devices.map { it.id })
    upsertSyncState(state)
  }

  @Transaction
  suspend fun clear() {
    deleteDevices()
    deleteReports()
    deleteSyncStates()
  }
}
