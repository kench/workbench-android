package tv.kenley.workbench.pebble

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.rebble.pebblekit2.client.BasePebbleListenerService
import io.rebble.pebblekit2.client.DefaultPebbleSender
import io.rebble.pebblekit2.common.model.PebbleDictionary
import io.rebble.pebblekit2.common.model.ReceiveResult
import io.rebble.pebblekit2.common.model.TransmissionResult
import io.rebble.pebblekit2.common.model.WatchIdentifier
import java.util.UUID
import javax.inject.Inject

/** How the service reaches Hilt's graph. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WatchEntryPoint {
  fun bridge(): WatchBridge
}

/**
 * Where the Pebble app delivers the watch app's messages (PebbleKit Android 2). It acknowledges
 * them at once and leaves the work to [WatchBridge], which outlives the service's binding.
 *
 * It takes the bridge from an entry point rather than being an `@AndroidEntryPoint`: PebbleKit's
 * classes are Java 21 bytecode, which the Java subclass Hilt would generate can't extend while the
 * project compiles Java for 17.
 */
class WatchListenerService : BasePebbleListenerService() {
  private val bridge: WatchBridge by lazy {
    EntryPointAccessors.fromApplication(applicationContext, WatchEntryPoint::class.java).bridge()
  }

  override suspend fun onMessageReceived(
    watchappUUID: UUID,
    data: PebbleDictionary,
    watch: WatchIdentifier,
  ): ReceiveResult {
    if (watchappUUID != WatchProtocol.APP) return ReceiveResult.Nack
    bridge.received(data)
    return ReceiveResult.Ack
  }

  override fun onAppOpened(watchappUUID: UUID, watch: WatchIdentifier) {
    if (watchappUUID == WatchProtocol.APP) bridge.opened()
  }

  override fun onAppClosed(watchappUUID: UUID, watch: WatchIdentifier) {
    if (watchappUUID == WatchProtocol.APP) bridge.closed()
  }
}

/** [WatchSender] through the Pebble app, with PebbleKit Android 2. */
internal class PebbleKitSender
@Inject
constructor(@ApplicationContext private val context: Context) : WatchSender {
  override suspend fun send(message: PebbleDictionary): Boolean {
    val sender = DefaultPebbleSender(context)
    return try {
      val results = sender.sendDataToPebble(WatchProtocol.APP, message)
      results?.values?.any { it == TransmissionResult.Success } == true
    } finally {
      sender.close()
    }
  }

  override fun text(id: Int): String = context.getString(id)
}

@Module
@InstallIn(SingletonComponent::class)
internal interface PebbleModule {
  @Binds fun sender(sender: PebbleKitSender): WatchSender
}
