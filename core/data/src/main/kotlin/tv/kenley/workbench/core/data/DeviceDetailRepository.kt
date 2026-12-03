package tv.kenley.workbench.core.data

import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import tv.kenley.workbench.core.local.BoardLinks
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceSource
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.network.StreamControl

/**
 * One device's reports, from the cache first (LLD 2, section 8.3). They're fetched from the
 * device's own board while it's on this network and Workbench is signed in to it, and from the
 * cloud otherwise.
 */
interface DeviceDetailRepository {
  fun location(deviceId: String): Flow<Cached<DeviceLocation?>>

  fun uplinks(deviceId: String): Flow<Cached<DeviceUplinks?>>

  fun streams(deviceId: String): Flow<Cached<DeviceStreams?>>

  /**
   * The board on this network that is [deviceId], or null. Searches for boards while collected;
   * refreshes read from the board only while something collects this.
   */
  fun board(deviceId: String): Flow<LocalBoard?>

  /**
   * Fetches the device's location, uplinks and streams into the cache, in parallel, skipping any
   * that [owner] refreshed without error less than [ifOlderThan] ago. Returns the first failure, if
   * any.
   */
  suspend fun refresh(
    owner: String,
    deviceId: String,
    ifOlderThan: Duration = Duration.ZERO,
  ): ApiResult<Unit>

  /**
   * Starts [streamId] on [deviceId] if [live], or stops it, through the device's board while it's
   * linked (or the cloud if the board doesn't answer), then refreshes the streams for [owner].
   */
  suspend fun changeStream(
    owner: String,
    deviceId: String,
    streamId: String,
    live: Boolean,
  ): ApiResult<Unit>
}

/** A kind of report: its row's `kind`, how it's stored and how it's fetched. */
private class ReportKind<T : Any>(
  val name: String,
  val serializer: KSerializer<T>,
  val fetch: suspend (DeviceSource, String) -> ApiResult<T>,
)

private val LOCATION =
  ReportKind("location", DeviceLocation.serializer()) { source, id -> source.location(id) }
private val UPLINKS =
  ReportKind("uplinks", DeviceUplinks.serializer()) { source, id -> source.uplinks(id) }
private val STREAMS =
  ReportKind("streams", DeviceStreams.serializer()) { source, id -> source.streams(id) }

// A report written by an older version may not read back; it's then shown as missing until the
// next refresh replaces it.
private val json = Json { ignoreUnknownKeys = true }

@Singleton
internal class CachedDeviceDetailRepository
@Inject
constructor(
  private val dao: HeliosDao,
  private val source: DeviceSource,
  private val streams: StreamControl,
  private val boards: BoardLinks,
  private val clock: Clock,
  private val changes: CacheChanges,
) : DeviceDetailRepository {
  private val mutex = Mutex()

  override fun location(deviceId: String) = read(deviceId, LOCATION)

  override fun uplinks(deviceId: String) = read(deviceId, UPLINKS)

  override fun streams(deviceId: String) = read(deviceId, STREAMS)

  override fun board(deviceId: String): Flow<LocalBoard?> =
    boards.linked.map { it[deviceId] }.distinctUntilChanged()

  override suspend fun refresh(
    owner: String,
    deviceId: String,
    ifOlderThan: Duration,
  ): ApiResult<Unit> = mutex.withLock {
    val results = coroutineScope {
      listOf(LOCATION, UPLINKS, STREAMS)
        .map { kind -> async { refresh(owner, deviceId, kind, ifOlderThan) } }
        .awaitAll()
    }
    changes.changed()
    results.firstOrNull { it is ApiResult.Failure } ?: ApiResult.Success(Unit)
  }

  override suspend fun changeStream(
    owner: String,
    deviceId: String,
    streamId: String,
    live: Boolean,
  ): ApiResult<Unit> {
    val local = boards.streamsFor(deviceId)?.change(deviceId, streamId, live)
    val result =
      if (local == null || local == ApiResult.Failure(ApiError.Offline)) {
        streams.change(deviceId, streamId, live)
      } else {
        local
      }
    if (result is ApiResult.Success) {
      mutex.withLock { refresh(owner, deviceId, STREAMS, Duration.ZERO) }
      changes.changed()
    }
    return result
  }

  private fun <T : Any> read(deviceId: String, kind: ReportKind<T>): Flow<Cached<T?>> =
    dao.report(deviceId, kind.name).map { row ->
      Cached(
        value =
          row?.json?.let { runCatching { json.decodeFromString(kind.serializer, it) }.getOrNull() },
        owner = row?.owner,
        fetchedAt = row?.fetchedAt?.let(Instant::ofEpochMilli),
        lastError = row?.error?.let(::decodeApiError),
      )
    }

  private suspend fun <T : Any> refresh(
    owner: String,
    deviceId: String,
    kind: ReportKind<T>,
    maxAge: Duration,
  ): ApiResult<Unit> {
    val previous = dao.currentReport(deviceId, kind.name)
    val mine = previous?.owner == owner
    if (clock.isFresh(mine, previous?.fetchedAt, previous?.error, maxAge)) {
      return ApiResult.Success(Unit)
    }
    return when (val result = fetch(deviceId, kind)) {
      is ApiResult.Success -> {
        val report = json.encodeToString(kind.serializer, result.value)
        dao.upsertReport(ReportEntity(deviceId, kind.name, owner, clock.millis(), null, report))
        ApiResult.Success(Unit)
      }
      is ApiResult.Failure -> {
        val error = result.error.encode()
        dao.upsertReport(
          if (mine) checkNotNull(previous).copy(error = error)
          else
            ReportEntity(deviceId, kind.name, owner, fetchedAt = null, error = error, json = null),
        )
        result
      }
    }
  }

  /** From the device's board if it answers, else from the cloud. */
  private suspend fun <T : Any> fetch(deviceId: String, kind: ReportKind<T>): ApiResult<T> {
    val local = boards.sourceFor(deviceId)?.let { kind.fetch(it, deviceId) }
    return if (local is ApiResult.Success) local else kind.fetch(source, deviceId)
  }
}

private suspend fun StreamControl.change(deviceId: String, streamId: String, live: Boolean) =
  if (live) start(deviceId, streamId) else stop(deviceId, streamId)
