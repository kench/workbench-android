package tv.kenley.workbench.feature.dashboard

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.testing.MainDispatcherRule

class DashboardViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val auth = FakeAuthRepository(AuthState.Loading)
  private val repository = FakeDeviceRepository(ApiResult.Success(listOf(device("t-1"))))
  private val viewModel = DashboardViewModel(auth, repository)

  @Test
  fun followsTheSignIn() = runTest {
    viewModel.devices.test {
      assertEquals(DevicesCardState.Loading, awaitItem())
      auth.state.value = AuthState.NotConfigured
      assertEquals(DevicesCardState.NotConfigured, awaitItem())
      auth.state.value = AuthState.SignedOut()
      assertEquals(DevicesCardState.NotSignedIn, awaitItem())
      auth.state.value = signedIn
      assertEquals(DevicesCardState.Devices(listOf(device("t-1"))), awaitLoaded())
    }
  }

  @Test
  fun mapsEachError() = runTest {
    auth.state.value = signedIn
    val expected =
      // No two in a row are equal, or the state wouldn't change.
      mapOf(
        ApiError.BadResponse to DevicesCardState.Failed(offline = false),
        ApiError.Offline to DevicesCardState.Failed(offline = true),
        ApiError.Http(500, null) to DevicesCardState.Failed(offline = false),
        ApiError.NotSignedIn to DevicesCardState.NotSignedIn,
        ApiError.NotConfigured to DevicesCardState.NotConfigured,
      )
    viewModel.devices.test {
      assertEquals(DevicesCardState.Devices(listOf(device("t-1"))), awaitLoaded())
      for ((error, state) in expected) {
        repository.result = ApiResult.Failure(error)
        viewModel.reload()
        assertEquals(state, awaitLoaded())
      }
      assertEquals(1 + expected.size, repository.calls)
    }
  }

  /** Skips the Loading state, which a fast load may or may not show. */
  private suspend fun ReceiveTurbine<DevicesCardState>.awaitLoaded(): DevicesCardState {
    var item = awaitItem()
    while (item == DevicesCardState.Loading) item = awaitItem()
    return item
  }

  @Test
  fun online_countsEnabledConnectedDevices() {
    val state =
      DevicesCardState.Devices(
        listOf(
          device("a"),
          device("b", connected = false),
          device("c", enabled = false),
          device("d", connected = null),
        ),
      )

    assertEquals(1, state.online)
  }
}
