package tv.kenley.workbench.core.data

import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tv.kenley.workbench.core.auth.SignOutListener
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceSource
import tv.kenley.workbench.core.network.HeliosDevice

/**
 * Cached data and how its last refresh went (LLD 2, section 8.3).
 *
 * @property owner the subject of the person the data belongs to, or null when nothing is cached.
 * @property fetchedAt when [value] was last refreshed, or null if it never was.
 * @property lastError why the last refresh failed, or null if it succeeded.
 */
data class Cached<out T>(
  val value: T,
  val owner: String?,
  val fetchedAt: Instant?,
  val lastError: ApiError?,
)

/** The signed-in person's Helios devices, from the cache first (stale-while-revalidate). */
interface DeviceRepository {
  /** The cached devices, by thing name. Updates after every [refresh]. */
  val devices: Flow<Cached<List<HeliosDevice>>>

  /**
   * Fetches [owner]'s devices from the Control API into the cache, unless [owner]'s cache was
   * refreshed without error less than [ifOlderThan] ago.
   */
  suspend fun refresh(owner: String, ifOlderThan: Duration = Duration.ZERO): ApiResult<Unit>

  companion object {
    /** How old the cache can be before opening the app refreshes it (LLD 2, section 9). */
    val FRESH_FOR: Duration = Duration.ofMinutes(2)
  }
}

private const val DEVICES = "devices"

@Singleton
internal class CachedDeviceRepository
@Inject
constructor(
  private val dao: HeliosDao,
  private val source: DeviceSource,
  private val clock: Clock,
  private val changes: CacheChanges,
) : DeviceRepository {
  private val mutex = Mutex()

  override val devices: Flow<Cached<List<HeliosDevice>>> =
    combine(dao.devices(), dao.syncState(DEVICES)) { devices, state ->
      Cached(
        value = devices.map { it.toDevice() },
        owner = state?.owner,
        fetchedAt = state?.fetchedAt?.let(Instant::ofEpochMilli),
        lastError = state?.error?.let(::decodeApiError),
      )
    }

  override suspend fun refresh(owner: String, ifOlderThan: Duration): ApiResult<Unit> =
    mutex.withLock {
      // Checked inside the lock, so a refresh that waited for another one doesn't repeat it.
      if (isFresh(owner, ifOlderThan)) ApiResult.Success(Unit)
      else fetch(owner).also { changes.changed() }
    }

  private suspend fun isFresh(owner: String, maxAge: Duration): Boolean {
    val state = dao.currentSyncState(DEVICES) ?: return false
    return clock.isFresh(state.owner == owner, state.fetchedAt, state.error, maxAge)
  }

  private suspend fun fetch(owner: String): ApiResult<Unit> =
    when (val result = source.devices()) {
      is ApiResult.Success -> {
        val state = SyncStateEntity(DEVICES, owner, clock.millis(), error = null)
        dao.replaceDevices(result.value.map { it.toEntity() }, state)
        ApiResult.Success(Unit)
      }
      is ApiResult.Failure -> {
        val previous = dao.currentSyncState(DEVICES)
        if (previous?.owner == owner) {
          dao.upsertSyncState(previous.copy(error = result.error.encode()))
        } else {
          // Someone else's devices are no use to this person, even as a fallback.
          dao.replaceDevices(
            emptyList(),
            SyncStateEntity(DEVICES, owner, fetchedAt = null, error = result.error.encode()),
          )
        }
        result
      }
    }
}

/** Whether data refreshed at [fetchedAt] is still good for [maxAge]. */
internal fun Clock.isFresh(mine: Boolean, fetchedAt: Long?, error: String?, maxAge: Duration) =
  mine && error == null && fetchedAt != null && millis() - fetchedAt < maxAge.toMillis()

/**
 * Signing out deletes the cache (LLD 2, section 3.5). It needs only the database: the repository
 * reaches the API client, which needs the auth manager that calls this.
 */
internal class ClearCacheOnSignOut
@Inject
constructor(private val dao: HeliosDao, private val changes: CacheChanges) : SignOutListener {
  override suspend fun onSignedOut() {
    dao.clear()
    changes.changed()
  }
}
