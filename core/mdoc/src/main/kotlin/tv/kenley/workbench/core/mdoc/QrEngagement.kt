package tv.kenley.workbench.core.mdoc

import kotlin.io.encoding.Base64
import org.multipaz.cbor.Cbor
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethodBle
import org.multipaz.mdoc.engagement.DeviceEngagement

/** What a reader needs from a wallet's QR code to start an ISO 18013-5 session over BLE. */
data class QrEngagement(
  val version: String,
  val deviceEngagement: ByteArray,
  val bleOptions: List<BleOption>,
) {
  /** One BLE connection method the wallet offers. */
  data class BleOption(
    val peripheralServerMode: Boolean,
    val centralClientMode: Boolean,
    val serviceUuid: String?,
  )

  override fun equals(other: Any?): Boolean =
    other is QrEngagement &&
      version == other.version &&
      deviceEngagement.contentEquals(other.deviceEngagement) &&
      bleOptions == other.bleOptions

  override fun hashCode(): Int =
    (version.hashCode() * HASH_PRIME + deviceEngagement.contentHashCode()) * HASH_PRIME +
      bleOptions.hashCode()

  companion object {
    private const val SCHEME = "mdoc:"
    private const val HASH_PRIME = 31
    private val base64Url = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    /** Parses the `mdoc:` URI from a wallet's QR code, or returns null if it isn't one. */
    fun parse(qrText: String): QrEngagement? =
      qrText
        .takeIf { it.startsWith(SCHEME) }
        ?.let { runCatching { base64Url.decode(it.removePrefix(SCHEME)) }.getOrNull() }
        ?.let { bytes ->
          runCatching { DeviceEngagement.fromDataItem(Cbor.decode(bytes)) }
            .getOrNull()
            ?.let { QrEngagement(it.version, bytes, bleOptions(it)) }
        }

    private fun bleOptions(engagement: DeviceEngagement): List<BleOption> =
      engagement.connectionMethods.filterIsInstance<MdocConnectionMethodBle>().map {
        BleOption(
          peripheralServerMode = it.supportsPeripheralServerMode,
          centralClientMode = it.supportsCentralClientMode,
          serviceUuid = (it.peripheralServerModeUuid ?: it.centralClientModeUuid)?.toString(),
        )
      }
  }
}
