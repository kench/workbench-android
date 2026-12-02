package tv.kenley.workbench.core.local

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal interface LocalModule {
  @Binds fun boardDiscovery(discovery: NsdBoardDiscovery): BoardDiscovery
}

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
