package tv.kenley.workbench.feature.dashboard

import app.cash.turbine.test
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.testing.MainDispatcherRule
import tv.kenley.workbench.feature.dashboard.DevicesCardState.Notice

class DashboardViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val auth = FakeAuthRepository(AuthState.Loading)
  private val repository = FakeDeviceRepository(ApiResult.Success(listOf(device("t-1"))))

  private fun viewModel() = DashboardViewModel(auth, repository)

  @Test
  fun followsTheSignIn() = runTest {
    val viewModel = viewModel()
    viewModel.devices.test {
      assertEquals(DevicesCardState(refreshing = true), awaitItem())
      auth.state.value = AuthState.NotConfigured
      assertEquals(DevicesCardState(notice = Notice.NotConfigured), awaitItem())
      auth.state.value = AuthState.SignedOut()
      assertEquals(DevicesCardState(notice = Notice.NotSignedIn), awaitItem())
      auth.state.value = signedIn
      assertEquals(DevicesCardState(listOf(device("t-1")), fetchedAt), expectMostRecentItem())
    }
    assertEquals(listOf("person-1"), repository.owners)
  }

  @Test
  fun showsTheCacheWhileRefreshing() = runTest {
    auth.state.value = signedIn
    repository.cache(listOf(device("cached")))
    repository.gate = CompletableDeferred()
    val viewModel = viewModel()

    viewModel.devices.test {
      assertEquals(
        DevicesCardState(listOf(device("cached")), fetchedAt, refreshing = true),
        expectMostRecentItem(),
      )
      repository.gate?.complete(Unit)
      assertEquals(DevicesCardState(listOf(device("t-1")), fetchedAt), expectMostRecentItem())
    }
  }

  @Test
  fun failedRefresh_keepsTheCacheAndSaysWhy() = runTest {
    auth.state.value = signedIn
    repository.cache(listOf(device("cached")))
    val expected =
      mapOf(
        // No two in a row are the same notice, or the state wouldn't change.
        ApiError.Offline to Notice.Offline,
        ApiError.BadResponse to Notice.Failed,
        ApiError.NotSignedIn to Notice.NotSignedIn,
        ApiError.Http(500, null) to Notice.Failed,
        ApiError.NotConfigured to Notice.NotConfigured,
      )
    // Not the first expected error, so each one changes the state.
    repository.result = ApiResult.Failure(ApiError.Http(503, null))
    val viewModel = viewModel()

    viewModel.devices.test {
      for ((error, notice) in expected) {
        repository.result = ApiResult.Failure(error)
        viewModel.reload()
        assertEquals(
          DevicesCardState(listOf(device("cached")), fetchedAt, notice = notice),
          expectMostRecentItem(),
        )
      }
    }
  }

  @Test
  fun retryInProgress_hidesTheOldError() = runTest {
    auth.state.value = signedIn
    repository.cache(listOf(device("cached")), error = ApiError.Offline)
    repository.gate = CompletableDeferred()
    val viewModel = viewModel()

    viewModel.devices.test {
      assertEquals(
        DevicesCardState(listOf(device("cached")), fetchedAt, refreshing = true),
        expectMostRecentItem(),
      )
      repository.gate?.complete(Unit)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun someoneElsesCache_isNotShown() = runTest {
    auth.state.value = signedIn
    repository.cache(listOf(device("theirs")), owner = "person-2")
    repository.result = ApiResult.Failure(ApiError.Offline)
    val viewModel = viewModel()

    viewModel.devices.test {
      assertEquals(DevicesCardState(notice = Notice.Offline), expectMostRecentItem())
    }
  }

  @Test
  fun expiredSession_keepsShowingTheCache() = runTest {
    auth.state.value = AuthState.SignedOut(AuthState.SignedOut.Reason.SessionExpired)
    repository.cache(listOf(device("cached")))
    val viewModel = viewModel()

    viewModel.devices.test {
      assertEquals(
        DevicesCardState(listOf(device("cached")), fetchedAt, notice = Notice.SessionExpired),
        expectMostRecentItem(),
      )
      repository.devices.value = nothingCached
      assertEquals(DevicesCardState(notice = Notice.SessionExpired), awaitItem())
    }
    assertEquals(emptyList<String>(), repository.owners)
  }

  @Test
  fun refreshesOncePerSignIn_andOnReload() = runTest {
    val viewModel = viewModel()
    viewModel.reload() // Nobody is signed in yet: nothing to refresh.
    auth.state.value = signedIn
    auth.state.value = AuthState.SignedIn(Account("person-1", "New name"))
    viewModel.reload()
    auth.state.value = AuthState.SignedIn(Account("person-2", null))

    assertEquals(listOf("person-1", "person-1", "person-2"), repository.owners)
    // Signing in skips a cache the background refresh just filled; Retry always fetches.
    val fresh = DeviceRepository.FRESH_FOR
    assertEquals(listOf(fresh, Duration.ZERO, fresh), repository.maxAges)
  }

  @Test
  fun reload_whileRefreshing_doesNothing() = runTest {
    auth.state.value = signedIn
    repository.gate = CompletableDeferred()
    val viewModel = viewModel()

    viewModel.reload()
    repository.gate?.complete(Unit)

    assertEquals(listOf("person-1"), repository.owners)
  }

  @Test
  fun online_countsEnabledConnectedDevices() {
    val state =
      DevicesCardState(
        listOf(
          device("a"),
          device("b", connected = false),
          device("c", enabled = false),
          device("d", connected = null),
        ),
      )

    assertEquals(1, state.online)
    assertEquals(0, DevicesCardState().online)
  }
}
