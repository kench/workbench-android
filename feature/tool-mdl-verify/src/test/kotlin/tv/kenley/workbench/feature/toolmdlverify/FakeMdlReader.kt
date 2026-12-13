package tv.kenley.workbench.feature.toolmdlverify

import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import tv.kenley.workbench.core.mdoc.ClaimValue
import tv.kenley.workbench.core.mdoc.IssuerInfo
import tv.kenley.workbench.core.mdoc.MdlElement
import tv.kenley.workbench.core.mdoc.MdlReadResult
import tv.kenley.workbench.core.mdoc.MdlReader
import tv.kenley.workbench.core.mdoc.QrEngagement

/** Answers each read with [result] once it's completed. */
class FakeMdlReader : MdlReader {
  val result = CompletableDeferred<MdlReadResult>()
  val reads = mutableListOf<Pair<QrEngagement, Set<MdlElement>>>()

  override suspend fun read(engagement: QrEngagement, elements: Set<MdlElement>): MdlReadResult {
    reads += engagement to elements
    return result.await()
  }
}

val VERIFIED =
  MdlReadResult.Verified(
    claims =
      mapOf(
        MdlElement.FAMILY_NAME to ClaimValue.Text("Mustermann"),
        MdlElement.AGE_OVER_21 to ClaimValue.Flag(true),
        MdlElement.PORTRAIT to ClaimValue.Image(byteArrayOf(1, 2, 3)),
        MdlElement.DOCUMENT_NUMBER to ClaimValue.Other("42"),
      ),
    issuer = IssuerInfo(subject = "CN=Utopia DS", trustedBy = "Utopia IACA"),
    validUntil = Instant.fromEpochSeconds(2_000_000_000),
  )
