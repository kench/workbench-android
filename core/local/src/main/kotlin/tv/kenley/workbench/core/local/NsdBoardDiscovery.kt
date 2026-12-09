package tv.kenley.workbench.core.local

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.InetAddress
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * [BoardDiscovery] on Android's DNS-SD ([NsdManager]). It needs a real network, so it's kept thin
 * and left out of coverage; [boardHostname] and [BoardTable] hold the logic and are tested.
 */
internal class NsdBoardDiscovery @Inject constructor(@ApplicationContext context: Context) :
  BoardDiscovery {
  private val nsd = context.getSystemService(NsdManager::class.java)
  private val executor = Executor { it.run() }

  override val boards: Flow<BoardSearch> = callbackFlow {
    val table = BoardTable()
    send(table.current())
    // Android 13 resolves one service at a time, so found services queue here.
    val found = Channel<NsdServiceInfo>(Channel.UNLIMITED)
    val listener =
      object : NsdManager.DiscoveryListener {
        override fun onServiceFound(info: NsdServiceInfo) {
          found.trySend(info)
        }

        override fun onServiceLost(info: NsdServiceInfo) {
          launch { send(table.lost(info.serviceName)) }
        }

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
          trySend(BoardSearch.Failed)
          close()
        }

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

        override fun onDiscoveryStarted(serviceType: String) = Unit

        override fun onDiscoveryStopped(serviceType: String) = Unit
      }
    try {
      nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    } catch (expected: SecurityException) {
      // No local network permission (Android 17 and later).
      send(BoardSearch.Failed)
      close()
    }
    launch {
      for (info in found) {
        boardOf(info)?.let { send(table.found(info.serviceName, it)) }
      }
    }
    awaitClose {
      found.close()
      // Already stopped, if it failed to start: nothing to undo.
      val _ = runCatching { nsd.stopServiceDiscovery(listener) }
    }
  }

  private class Resolved(val port: Int, val addresses: List<InetAddress>)

  /** The board behind [info], or null when it isn't a Helios console or won't resolve. */
  private suspend fun boardOf(info: NsdServiceInfo): LocalBoard? {
    val hostname = boardHostname(info.serviceName) ?: return null
    return resolve(info)?.let { localBoard(hostname, it.port, it.addresses) }
  }

  private suspend fun resolve(info: NsdServiceInfo): Resolved? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      resolveWithCallback(info)
    } else {
      resolveLegacy(info)
    }

  @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  private suspend fun resolveWithCallback(info: NsdServiceInfo): Resolved? =
    suspendCancellableCoroutine { continuation ->
      val callback =
        object : NsdManager.ServiceInfoCallback {
          override fun onServiceUpdated(resolved: NsdServiceInfo) {
            if (continuation.isActive) {
              continuation.resume(Resolved(resolved.port, resolved.hostAddresses))
            }
            val _ = runCatching { nsd.unregisterServiceInfoCallback(this) }
          }

          override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
            if (continuation.isActive) continuation.resume(null)
          }

          override fun onServiceLost() = Unit

          override fun onServiceInfoCallbackUnregistered() = Unit
        }
      nsd.registerServiceInfoCallback(info, executor, callback)
      continuation.invokeOnCancellation {
        val _ = runCatching { nsd.unregisterServiceInfoCallback(callback) }
      }
    }

  @Suppress("DEPRECATION") // The only way before Android 14.
  private suspend fun resolveLegacy(info: NsdServiceInfo): Resolved? =
    suspendCancellableCoroutine { continuation ->
      nsd.resolveService(
        info,
        object : NsdManager.ResolveListener {
          override fun onServiceResolved(resolved: NsdServiceInfo) {
            if (continuation.isActive) {
              continuation.resume(Resolved(resolved.port, listOfNotNull(resolved.host)))
            }
          }

          override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
            if (continuation.isActive) continuation.resume(null)
          }
        },
      )
    }
}
