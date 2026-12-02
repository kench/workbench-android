package tv.kenley.workbench.core.auth

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import java.io.File
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The scope [AuthManager] loads the saved session in. It lives as long as the app. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class AuthScope

internal const val TOKEN_FILE = "auth.bin"

@Module
@InstallIn(SingletonComponent::class)
internal interface AuthBindings {
  @Binds fun authRepository(manager: AuthManager): AuthRepository

  @Binds fun accessTokenProvider(manager: AuthManager): AccessTokenProvider

  @Binds fun diagnosticLog(log: LogcatDiagnosticLog): DiagnosticLog

  /** Empty until a module that keeps per-person data binds a listener. */
  @Multibinds fun signOutListeners(): Set<SignOutListener>
}

@Module
@InstallIn(SingletonComponent::class)
internal object AuthModule {
  @Provides fun identityConfig(): IdentityConfig = IdentityConfig.Workbench

  @Provides fun clock(): Clock = Clock.systemUTC()

  @Provides
  @Singleton
  @AuthScope
  fun authScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  @Provides
  @Singleton
  fun oidcClient(@ApplicationContext context: Context, config: IdentityConfig): OidcClient =
    AppAuthOidcClient(context, config, Dispatchers.IO)

  @Provides
  @Singleton
  fun tokenStore(@ApplicationContext context: Context): TokenStore =
    EncryptedFileTokenStore(
      file = File(context.noBackupFilesDir, TOKEN_FILE),
      aead = { keystoreAead(context) },
      ioDispatcher = Dispatchers.IO,
    )
}
