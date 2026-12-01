package tv.kenley.workbench.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkModuleTest {
  @Test
  fun providesTheControlApi() {
    val client = NetworkModule.okHttpClient(FakeTokens())

    assertEquals(1, client.interceptors.size)
    NetworkModule.heliosControl(client)
    assertEquals(HELIOS_CONTROL_API_URL.isNotBlank(), NetworkModule.configured())
  }
}
