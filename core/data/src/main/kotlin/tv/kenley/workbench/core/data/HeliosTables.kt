package tv.kenley.workbench.core.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.HeliosDevice

/** A row of `helios_device` (LLD 2, section 8.2). */
@Entity(tableName = "helios_device")
internal data class DeviceEntity(
  @PrimaryKey val id: String,
  @ColumnInfo(name = "thing_name") val thingName: String,
  /** A [HeliosDevice.Role] name. */
  val role: String,
  val enabled: Boolean,
  val connected: Boolean?,
  /** Epoch milliseconds. */
  @ColumnInfo(name = "connection_changed_at") val connectionChangedAt: Long?,
  @ColumnInfo(name = "helios_version") val heliosVersion: String?,
  /** Its name for people, if it has one (added in version 3). */
  val name: String? = null,
)

/**
 * A row of `sync_state`: how one data set's last refresh went, and whose data it is. [owner] is the
 * signed-in person's subject, so one person never sees another's cache.
 */
@Entity(tableName = "sync_state")
internal data class SyncStateEntity(
  @PrimaryKey val key: String,
  val owner: String,
  /** Epoch milliseconds of the last successful refresh, or null before the first one. */
  @ColumnInfo(name = "fetched_at") val fetchedAt: Long?,
  /** The last refresh's [ApiError], encoded by [encode], or null if it succeeded. */
  val error: String?,
)

/**
 * A row of `helios_device_report`: one of a device's reports (location, uplinks), with its sync
 * state, since there's one per device. Rows go with their device.
 */
@Entity(tableName = "helios_device_report", primaryKeys = ["device_id", "kind"])
internal data class ReportEntity(
  @ColumnInfo(name = "device_id") val deviceId: String,
  val kind: String,
  val owner: String,
  /** Epoch milliseconds of the last successful refresh, or null before the first one. */
  @ColumnInfo(name = "fetched_at") val fetchedAt: Long?,
  /** The last refresh's [ApiError], encoded by [encode], or null if it succeeded. */
  val error: String?,
  /** The report as JSON, or null before the first successful refresh. */
  val json: String?,
)

internal fun HeliosDevice.toEntity() =
  DeviceEntity(
    id = id,
    thingName = thingName,
    name = name,
    role = role.name,
    enabled = enabled,
    connected = connected,
    connectionChangedAt = connectionChangedAt?.toEpochMilli(),
    heliosVersion = heliosVersion,
  )

internal fun DeviceEntity.toDevice() =
  HeliosDevice(
    id = id,
    thingName = thingName,
    name = name,
    role = HeliosDevice.Role.entries.firstOrNull { it.name == role } ?: HeliosDevice.Role.Unknown,
    enabled = enabled,
    connected = connected,
    connectionChangedAt = connectionChangedAt?.let(Instant::ofEpochMilli),
    heliosVersion = heliosVersion,
  )

private const val HTTP = "http"

/** `http`, the status and the error type. */
private const val HTTP_PARTS = 3

internal fun ApiError.encode(): String =
  when (this) {
    ApiError.NotConfigured -> "not-configured"
    ApiError.NotSignedIn -> "not-signed-in"
    ApiError.Offline -> "offline"
    ApiError.BadResponse -> "bad-response"
    is ApiError.Http -> "$HTTP:$status:${type.orEmpty()}"
  }

/** The [ApiError] that [encode] gave [encoded]. Anything unreadable is a [ApiError.BadResponse]. */
internal fun decodeApiError(encoded: String): ApiError =
  when (encoded) {
    "not-configured" -> ApiError.NotConfigured
    "not-signed-in" -> ApiError.NotSignedIn
    "offline" -> ApiError.Offline
    else -> {
      val parts = encoded.split(':', limit = HTTP_PARTS)
      val status = parts.getOrNull(1)?.toIntOrNull()
      if (parts.size == HTTP_PARTS && parts[0] == HTTP && status != null) {
        ApiError.Http(status, parts[2].ifEmpty { null })
      } else {
        ApiError.BadResponse
      }
    }
  }
