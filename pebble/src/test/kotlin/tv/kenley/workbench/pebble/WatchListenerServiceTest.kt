package tv.kenley.workbench.pebble

import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import io.rebble.pebblekit2.common.model.PebbleDictionary
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem
import io.rebble.pebblekit2.common.model.ReceiveResult
import io.rebble.pebblekit2.common.model.WatchIdentifier
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@HiltAndroidTest
@UninstallModules(PebbleModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class WatchListenerServiceTest {
  @get:Rule val hiltRule = HiltAndroidRule(this)

  private val watch = WatchIdentifier("watch-1")

  @Test
  fun answersOnlyTheWorkbenchWatchApp() = runBlocking {
    val service = Robolectric.buildService(WatchListenerService::class.java).create().get()
    val list =
      mapOf(WatchProtocol.COMMAND to PebbleDictionaryItem.UInt8(WatchProtocol.COMMAND_LIST))

    assertEquals(ReceiveResult.Nack, service.onMessageReceived(UUID.randomUUID(), list, watch))
    assertEquals(ReceiveResult.Ack, service.onMessageReceived(WatchProtocol.APP, list, watch))

    service.onAppOpened(UUID.randomUUID(), watch)
    service.onAppOpened(WatchProtocol.APP, watch)
    service.onAppClosed(UUID.randomUUID(), watch)
    service.onAppClosed(WatchProtocol.APP, watch)
  }

  @Module
  @InstallIn(SingletonComponent::class)
  object NoWatch {
    @Provides
    fun sender(): WatchSender =
      object : WatchSender {
        override suspend fun send(message: PebbleDictionary) = true

        override fun text(id: Int) = ""
      }
  }
}
