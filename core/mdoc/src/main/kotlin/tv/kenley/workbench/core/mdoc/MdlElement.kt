package tv.kenley.workbench.core.mdoc

/** The ISO 18013-5 mDL document type and namespace. */
object Mdl {
  const val DOC_TYPE = "org.iso.18013.5.1.mDL"
  const val NAMESPACE = "org.iso.18013.5.1"
}

/** mDL data elements the verifier can ask for, by their ISO 18013-5 identifiers. */
enum class MdlElement(val id: String) {
  FAMILY_NAME("family_name"),
  GIVEN_NAME("given_name"),
  BIRTH_DATE("birth_date"),
  AGE_OVER_21("age_over_21"),
  PORTRAIT("portrait"),
  DOCUMENT_NUMBER("document_number"),
  EXPIRY_DATE("expiry_date"),
  ISSUING_AUTHORITY("issuing_authority");

  companion object {
    fun fromId(id: String): MdlElement? = entries.firstOrNull { it.id == id }
  }
}
