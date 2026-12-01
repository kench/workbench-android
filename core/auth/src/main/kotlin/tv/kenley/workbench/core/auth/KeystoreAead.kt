package tv.kenley.workbench.core.auth

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplate
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import com.google.crypto.tink.integration.android.AndroidKeysetManager

/** Kept out of backups in the app's data extraction rules, with the token file. */
internal const val KEYSET_PREFERENCES = "workbench_auth_keyset"
private const val KEYSET_NAME = "token_keyset"
private const val MASTER_KEY_URI = "android-keystore://workbench_auth_master_key"

/**
 * An AES-256-GCM [Aead] whose keyset is saved in shared preferences, encrypted by a key that never
 * leaves the Android Keystore (LLD 2, section 4). Robolectric has no Android Keystore, so Kover
 * leaves this file out; [EncryptedFileTokenStore] is tested with an in-memory keyset.
 */
internal fun keystoreAead(context: Context): Aead {
  AeadConfig.register()
  return AndroidKeysetManager.Builder()
    .withSharedPref(context.applicationContext, KEYSET_NAME, KEYSET_PREFERENCES)
    .withKeyTemplate(KeyTemplate.createFrom(PredefinedAeadParameters.AES256_GCM))
    .withMasterKeyUri(MASTER_KEY_URI)
    .build()
    .keysetHandle
    .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
}
