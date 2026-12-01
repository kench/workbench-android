package tv.kenley.workbench.core.mdoc

import org.multipaz.cbor.Bstr
import org.multipaz.cbor.Cbor
import org.multipaz.cbor.DataItem
import org.multipaz.cbor.Simple
import org.multipaz.cbor.Tagged
import org.multipaz.cbor.Tstr

/** Turns an issuer-signed element value into something the screen can show. */
internal fun DataItem.toClaimValue(): ClaimValue =
  when {
    this is Tstr -> ClaimValue.Text(value)
    this == Simple.TRUE -> ClaimValue.Flag(true)
    this == Simple.FALSE -> ClaimValue.Flag(false)
    this is Bstr -> ClaimValue.Image(value)
    // full-date (1004) and tdate (0) wrap a text string.
    this is Tagged && taggedItem is Tstr -> ClaimValue.Text((taggedItem as Tstr).value)
    else -> ClaimValue.Other(Cbor.toDiagnostics(this))
  }
