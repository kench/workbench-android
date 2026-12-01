package tv.kenley.workbench.core.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityConfigTest {
  @Test
  fun workbench_asksForHeliosControl() {
    val config = IdentityConfig.Workbench

    assertEquals(listOf("openid", "https://helios-control.services.kenley.tv/read"), config.scopes)
    assertEquals("https://helios-control.services.kenley.tv", config.resource)
    assertTrue(config.redirectUri.startsWith("tv.kenley.workbench:/"))
    assertTrue(config.isConfigured)
  }

  @Test
  fun isConfigured_needsAClientId() {
    assertFalse(IdentityConfig.Workbench.copy(clientId = " ").isConfigured)
    assertTrue(IdentityConfig.Workbench.copy(clientId = "abc123").isConfigured)
  }
}
