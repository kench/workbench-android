package tv.kenley.workbench.core.mdoc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.multipaz.cbor.Bstr
import org.multipaz.cbor.Simple
import org.multipaz.cbor.Tagged
import org.multipaz.cbor.Tstr
import org.multipaz.cbor.toDataItem

class ClaimValuesTest {
  @Test
  fun text_isText() {
    assertEquals(ClaimValue.Text("MUSTERMANN"), Tstr("MUSTERMANN").toClaimValue())
  }

  @Test
  fun booleans_areFlags() {
    assertEquals(ClaimValue.Flag(true), Simple.TRUE.toClaimValue())
    assertEquals(ClaimValue.Flag(false), Simple.FALSE.toClaimValue())
  }

  @Test
  fun fullDate_isText() {
    val date = Tagged(Tagged.FULL_DATE_STRING, Tstr("1971-09-01"))

    assertEquals(ClaimValue.Text("1971-09-01"), date.toClaimValue())
  }

  @Test
  fun bytes_areAnImage() {
    val image = Bstr(byteArrayOf(1, 2, 3)).toClaimValue()

    assertEquals(ClaimValue.Image(byteArrayOf(1, 2, 3)), image)
    assertEquals(ClaimValue.Image(byteArrayOf(1, 2, 3)).hashCode(), image.hashCode())
    assertNotEquals(ClaimValue.Image(byteArrayOf(4)), image)
  }

  @Test
  fun anythingElse_isDiagnostics() {
    assertEquals(ClaimValue.Other("42"), 42L.toDataItem().toClaimValue())
  }

  @Test
  fun elements_roundTripTheirIds() {
    MdlElement.entries.forEach { assertEquals(it, MdlElement.fromId(it.id)) }
    assertEquals(null, MdlElement.fromId("resident_city"))
  }

  @Test
  fun verified_isTrustedOnlyWithATrustRoot() {
    fun verified(trustedBy: String?) =
      MdlReadResult.Verified(
        claims = emptyMap(),
        issuer = IssuerInfo(subject = "CN=Test DS", trustedBy = trustedBy),
        validUntil = kotlin.time.Instant.fromEpochSeconds(0),
      )

    assertTrue(verified("Test IACA").issuerTrusted)
    assertEquals(false, verified(null).issuerTrusted)
  }
}
