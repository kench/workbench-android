package tv.kenley.workbench.core.local

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.crypto.tink.Aead
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import tv.kenley.workbench.core.auth.AppSecrets

@Module
@InstallIn(SingletonComponent::class)
internal interface LocalBindings {
  @Binds fun boardDiscovery(discovery: RememberingDiscovery): BoardDiscovery

  @Binds fun boardSessions(sessions: HttpBoardSessions): BoardSessions

  @Binds fun boardLinks(links: HttpBoardLinks): BoardLinks
}

@Module
@InstallIn(SingletonComponent::class)
internal object LocalModule {
  @Provides
  @Singleton
  fun boardPasswords(
    @ApplicationContext context: Context,
    @AppSecrets secrets: dagger.Lazy<Aead>,
  ): BoardPasswords =
    EncryptedBoardPasswords(
      file = File(context.noBackupFilesDir, PASSWORD_FILE),
      seed = File(context.noBackupFilesDir, SEED_FILE),
      aead = secrets::get,
      ioDispatcher = Dispatchers.IO,
    )
}

/** The encrypted passwords, in `noBackupFilesDir` (never backed up or transferred). */
internal const val PASSWORD_FILE = "board-passwords.bin"

/**
 * Android 17 made local network access a runtime permission (`Manifest.permission`
 * `.ACCESS_LOCAL_NETWORK`, written out so older SDK levels can read it).
 */
const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

/**
 * Whether Workbench must ask for [LOCAL_NETWORK_PERMISSION] before it can find boards: only from
 * Android 17 (API 37), and only until it's granted.
 */
fun needsLocalNetworkPermission(context: Context, sdk: Int = Build.VERSION.SDK_INT): Boolean =
  sdk >= ANDROID_17 &&
    context.checkSelfPermission(LOCAL_NETWORK_PERMISSION) != PackageManager.PERMISSION_GRANTED

private const val ANDROID_17 = 37
