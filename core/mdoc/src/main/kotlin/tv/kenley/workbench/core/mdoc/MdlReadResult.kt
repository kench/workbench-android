package tv.kenley.workbench.core.mdoc

import kotlin.time.Instant

/** A data element's value, as far as the verifier shows it. */
sealed interface ClaimValue {
  data class Text(val value: String) : ClaimValue

  data class Flag(val value: Boolean) : ClaimValue

  class Image(val bytes: ByteArray) : ClaimValue {
    override fun equals(other: Any?): Boolean = other is Image && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()
  }

  /** A value this prototype doesn't format, shown as CBOR diagnostics. */
  data class Other(val diagnostics: String) : ClaimValue
}

/** Who signed the document, and whether a trust root vouches for them. */
data class IssuerInfo(
  /** The document signer certificate's subject. */
  val subject: String,
  /** The display name of the trust root that matched, or null if none did. */
  val trustedBy: String?,
)

/** The outcome of reading one mDL. */
sealed interface MdlReadResult {
  /** The response decrypted, its signatures checked out and it held an mDL. */
  data class Verified(
    val claims: Map<MdlElement, ClaimValue>,
    val issuer: IssuerInfo,
    val validUntil: Instant,
  ) : MdlReadResult {
    val issuerTrusted: Boolean
      get() = issuer.trustedBy != null
  }

  /** Reading or verifying failed at [stage]. */
  data class Failed(val stage: Stage, val detail: String?) : MdlReadResult

  enum class Stage {
    /** The QR code offered no BLE connection method. */
    NO_BLE,
    /** BLE connection or messaging failed. */
    TRANSPORT,
    /** The wallet returned an error status or no mDL. */
    NO_DOCUMENT,
    /** Signature, digest or validity checks failed. */
    VERIFICATION,
  }
}
