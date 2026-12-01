package tv.kenley.workbench.core.mdoc

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.io.bytestring.ByteString
import org.multipaz.crypto.X509Cert
import org.multipaz.trustmanagement.ConfigurableTrustManager
import org.multipaz.trustmanagement.TrustEntry
import org.multipaz.trustmanagement.TrustEntryVical
import org.multipaz.trustmanagement.TrustEntryX509Cert
import org.multipaz.trustmanagement.TrustManagerInterface
import org.multipaz.trustmanagement.TrustMetadata

/**
 * Issuer trust for the spike: IACA roots as PEM files in `assets/mdoc/iaca/` (test wallets, Google,
 * Apple) and signed VICALs in `assets/mdoc/vical/` (AAMVA). Production would fetch and refresh the
 * VICAL instead of bundling it.
 */
class TrustRoots @Inject constructor(@ApplicationContext private val context: Context) {
  fun trustManager(): TrustManagerInterface {
    val iacas =
      list(IACA_DIR).map { name ->
        TrustEntryX509Cert(
          identifier = "iaca:$name",
          metadata = TrustMetadata(displayName = name.substringBeforeLast('.')),
          certificate = X509Cert.fromPem(read("$IACA_DIR/$name").decodeToString()),
        )
      }
    val vicals =
      list(VICAL_DIR).map { name ->
        TrustEntryVical(
          identifier = "vical:$name",
          metadata = TrustMetadata(displayName = name.substringBeforeLast('.')),
          encodedSignedVical = ByteString(read("$VICAL_DIR/$name")),
        )
      }
    return ConfigurableTrustManager("workbench", iacas + vicals as List<TrustEntry>)
  }

  private fun list(dir: String): List<String> = context.assets.list(dir).orEmpty().sorted()

  private fun read(path: String): ByteArray = context.assets.open(path).use { it.readBytes() }

  private companion object {
    const val IACA_DIR = "mdoc/iaca"
    const val VICAL_DIR = "mdoc/vical"
  }
}
