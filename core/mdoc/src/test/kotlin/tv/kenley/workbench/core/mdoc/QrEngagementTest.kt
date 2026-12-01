package tv.kenley.workbench.core.mdoc

import kotlin.io.encoding.Base64
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.multipaz.cbor.Cbor
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.EcCurve
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethodBle
import org.multipaz.mdoc.engagement.DeviceEngagement
import org.multipaz.util.UUID

class QrEngagementTest {
  private val uuid = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")

  private suspend fun walletQr(): String {
    val key = Crypto.createEcPrivateKey(EcCurve.P256).publicKey
    val bytes =
      Cbor.encode(
        DeviceEngagement.Builder(key, "1.0")
          .addConnectionMethod(MdocConnectionMethodBle(true, false, uuid, null, null, null))
          .build()
          .toDataItem(),
      )
    return "mdoc:" + Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)
  }

  @Test
  fun walletQr_yieldsBleOption() = runTest {
    val engagement = QrEngagement.parse(walletQr())!!

    assertEquals("1.0", engagement.version)
    assertEquals(
      listOf(QrEngagement.BleOption(true, false, uuid.toString())),
      engagement.bleOptions,
    )
  }

  @Test
  fun sameQr_isEqual() = runTest {
    val qr = walletQr()
    val a = QrEngagement.parse(qr)!!
    val b = QrEngagement.parse(qr)!!

    assertEquals(a, b)
    assertEquals(a.hashCode(), b.hashCode())
    assertNotEquals(a, QrEngagement.parse(walletQr()))
    assertTrue(a != Any())
  }

  @Test
  fun otherScheme_isRejected() {
    assertNull(QrEngagement.parse("https://example.com"))
  }

  @Test
  fun badBase64_isRejected() {
    assertNull(QrEngagement.parse("mdoc:***"))
  }

  @Test
  fun notAnEngagement_isRejected() {
    assertNull(QrEngagement.parse("mdoc:AAAA"))
  }
}
