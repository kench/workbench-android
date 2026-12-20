package tv.kenley.workbench.core.mdoc

/** Reads and verifies an mDL from a wallet that showed [QrEngagement] (ISO 18013-5, QR + BLE). */
interface MdlReader {
  suspend fun read(engagement: QrEngagement, elements: Set<MdlElement>): MdlReadResult
}
