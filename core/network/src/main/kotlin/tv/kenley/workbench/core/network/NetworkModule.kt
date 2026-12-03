package tv.kenley.workbench.core.network

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import javax.inject.Qualifier
import javax.inject.Singleton
import okhttp3.OkHttpClient
import tv.kenley.workbench.contract.heliocontrol.apis.DefaultApi
import tv.kenley.workbench.core.auth.AccessTokenProvider

/**
 * The Control API for clients with tokens: helios-cloud's `ControlTokenApiUrl` output, without a
 * trailing slash. It isn't a secret (the console's `config.json` serves it too). While it's blank,
 * [DeviceSource] answers [ApiError.NotConfigured].
 */
internal const val HELIOS_CONTROL_API_URL = "https://y67qx9zyp0.execute-api.us-west-2.amazonaws.com"

private val TIMEOUT: Duration = Duration.ofSeconds(20)

/** Whether [HELIOS_CONTROL_API_URL] is filled in. */
@Qualifier @Retention(AnnotationRetention.BINARY) internal annotation class HeliosControlConfigured

@Module
@InstallIn(SingletonComponent::class)
internal interface NetworkBindings {
  @Binds fun deviceSource(source: HeliosDeviceSource): DeviceSource

  @Binds fun streamControl(control: HttpStreamControl): StreamControl
}

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
  @Provides
  @Singleton
  fun okHttpClient(tokens: AccessTokenProvider): OkHttpClient =
    OkHttpClient.Builder().addInterceptor(AuthInterceptor(tokens)).callTimeout(TIMEOUT).build()

  @Provides
  @Singleton
  fun heliosControl(client: OkHttpClient): DefaultApi = DefaultApi(HELIOS_CONTROL_API_URL, client)

  @Provides @HeliosControlConfigured fun configured(): Boolean = HELIOS_CONTROL_API_URL.isNotBlank()
}
