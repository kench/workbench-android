package tv.kenley.workbench.core.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityConfigTest {
  @Test
  fun workbench_asksForHeliosControl() {
    val config = IdentityConfig.Workbench

    assertEquals(
      listOf(
        "openid",
        "https://helios-control.services.kenley.tv/read",
        "https://helios-control.services.kenley.tv/write",
      ),
      config.scopes,
    )
    assertEquals("https://helios-control.services.kenley.tv", config.resource)
    assertTrue(config.redirectUri.startsWith("tv.kenley.workbench:/"))
    assertTrue(config.isConfigured)
  }

  @Test
  fun workbench_usesTheUpdatedIssuerFormat() {
    // ID tokens carry this issuer; the older cognito-idp host fails AppAuth's issuer check.
    assertEquals(
      "https://issuer-cognito-idp.us-west-2.amazonaws.com/us-west-2_CldV7cnq6",
      IdentityConfig.Workbench.issuer,
    )
  }

  @Test
  fun isConfigured_needsAClientId() {
    assertFalse(IdentityConfig.Workbench.copy(clientId = " ").isConfigured)
    assertTrue(IdentityConfig.Workbench.copy(clientId = "abc123").isConfigured)
  }
}
