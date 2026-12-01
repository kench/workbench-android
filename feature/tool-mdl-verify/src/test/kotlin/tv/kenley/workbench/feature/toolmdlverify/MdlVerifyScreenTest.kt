package tv.kenley.workbench.feature.toolmdlverify

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.mdoc.ClaimValue
import tv.kenley.workbench.core.mdoc.IssuerInfo
import tv.kenley.workbench.core.mdoc.MdlElement
import tv.kenley.workbench.core.mdoc.MdlReadResult

@RunWith(AndroidJUnit4::class)
class MdlVerifyScreenTest {
  @get:Rule val composeTestRule = createComposeRule()

  private val calls = mutableListOf<String>()

  private fun show(state: VerifyState) {
    composeTestRule.setContent {
      MdlVerifyScreen(
        state = state,
        onScan = { calls += "scan" },
        onCancel = { calls += "cancel" },
        scanner = { Button(onClick = { calls += "qr" }) { Text("Fake camera") } },
      )
    }
  }

  @Test
  fun idle_offersAScan() {
    show(VerifyState.Idle)

    composeTestRule.onNodeWithText("Scan wallet QR code").performClick()

    assertEquals(listOf("scan"), calls)
  }

  @Test
  fun scanning_showsTheScannerAndCancel() {
    show(VerifyState.Scanning)

    composeTestRule.onNodeWithText("Fake camera").performClick()
    composeTestRule.onNodeWithText("Cancel").performClick()

    assertEquals(listOf("qr", "cancel"), calls)
  }

  @Test
  fun reading_saysSo() {
    show(VerifyState.Reading)

    composeTestRule
      .onNodeWithText("Reading over Bluetooth. Keep the phones close.")
      .assertIsDisplayed()
  }

  @Test
  fun notAnMdoc_saysSoAndOffersAScan() {
    show(VerifyState.NotAnMdoc)

    composeTestRule.onNodeWithText("That QR code isn't an mDL engagement.").assertIsDisplayed()
    composeTestRule.onNodeWithText("Scan wallet QR code").performClick()

    assertEquals(listOf("scan"), calls)
  }

  @Test
  fun trustedResult_showsIssuerAndClaims() {
    show(VerifyState.Done(VERIFIED))

    composeTestRule.onNodeWithText("Verified, issuer trusted by Utopia IACA").assertIsDisplayed()
    composeTestRule.onNodeWithText("Issuer: CN=Utopia DS").assertIsDisplayed()
    composeTestRule.onNodeWithText("family_name: Mustermann").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("age_over_21: Yes").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("document_number: 42").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Verify another").performClick()

    assertEquals(listOf("scan"), calls)
  }

  @Test
  fun untrustedResult_saysSo() {
    val untrusted =
      VERIFIED.copy(
        claims = mapOf(MdlElement.AGE_OVER_21 to ClaimValue.Flag(false)),
        issuer = IssuerInfo(subject = "CN=Unknown", trustedBy = null),
      )
    show(VerifyState.Done(untrusted))

    composeTestRule
      .onNodeWithText("Signatures valid, but the issuer isn't in the trust list")
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("age_over_21: No").assertIsDisplayed()
  }

  @Test
  fun failure_showsStageAndDetail() {
    show(VerifyState.Done(MdlReadResult.Failed(MdlReadResult.Stage.VERIFICATION, "bad digest")))

    composeTestRule
      .onNodeWithText("Verification failed (VERIFICATION): bad digest")
      .assertIsDisplayed()
  }
}
