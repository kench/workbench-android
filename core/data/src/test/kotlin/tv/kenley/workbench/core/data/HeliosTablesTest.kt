package tv.kenley.workbench.core.data

import org.junit.Assert.assertEquals
import org.junit.Test
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.HeliosDevice

class HeliosTablesTest {
  @Test
  fun apiErrors_roundTrip() {
    for (error in
      listOf(
        ApiError.NotConfigured,
        ApiError.NotSignedIn,
        ApiError.Offline,
        ApiError.BadResponse,
        ApiError.Http(429, "RateLimited"),
        ApiError.Http(500, null),
      )) {
      assertEquals(error, decodeApiError(error.encode()))
    }
  }

  @Test
  fun unreadableError_isABadResponse() {
    for (encoded in listOf("", "something-new", "http", "http:abc:x", "ftp:500:x")) {
      assertEquals(encoded, ApiError.BadResponse, decodeApiError(encoded))
    }
  }

  @Test
  fun unknownRole_readsAsUnknown() {
    val entity = DeviceEntity("d-1", "t-1", "Relay", true, null, null, null)

    assertEquals(HeliosDevice.Role.Unknown, entity.toDevice().role)
  }
}
