package tv.kenley.workbench.feature.dashboard

import app.cash.turbine.test
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.data.Cached
import tv.kenley.workbench.core.data.DeviceRepository
import tv.kenley.workbench.core.local.LocalBoard
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult
import tv.kenley.workbench.core.network.DeviceLocation
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.DeviceUplinks
import tv.kenley.workbench.core.testing.MainDispatcherRule
import tv.kenley.workbench.feature.dashboard.DevicesCardState.Notice

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceDetailViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val auth = FakeAuthRepository(AuthState.Loading)
  private val devices = FakeDeviceRepository(ApiResult.Success(emptyList()))
  private val reports =
    FakeDeviceDetailRepository(ApiResult.Success(location), ApiResult.Success(uplinks))

  private fun viewModel() = DeviceDetailViewModel("d-t-1", auth, devices, reports)

  @Test
  fun showsTheDeviceAndItsReports() = runTest {
    devices.cache(listOf(device("t-1"), device("t-2")))
    val viewModel = viewModel()

    viewModel.state.test {
      assertEquals(DeviceDetailState("d-t-1", refreshing = true), awaitItem())
      auth.state.value = signedIn

      assertEquals(
        DeviceDetailState(
          deviceId = "d-t-1",
          device = device("t-1"),
          location = CacheView(location, fetchedAt),
          uplinks = CacheView(uplinks, fetchedAt),
          streams = CacheView(DeviceStreams(emptyList()), fetchedAt),
          canRefresh = true,
        ),
        expectMostRecentItem(),
      )
    }
    assertEquals(
      listOf(Triple("person-1", "d-t-1", DeviceRepository.FRESH_FOR)),
      reports.refreshes,
    )
  }

  @Test
  fun findingTheBoard_readsFromItAtOnce() = runTest {
    auth.state.value = signedIn
    val viewModel = viewModel()

    viewModel.state.test {
      assertNull(expectMostRecentItem().board)
      reports.board.value = LocalBoard("pocket", "helios-pocket.local", 8080, emptyList())

      assertEquals("helios-pocket.local", expectMostRecentItem().board)
    }
    assertEquals(
      listOf(
        Triple("person-1", "d-t-1", DeviceRepository.FRESH_FOR),
        Triple("person-1", "d-t-1", Duration.ZERO),
      ),
      reports.refreshes,
    )
  }

  @Test
  fun changeStream_showsProgress_thenLooksAgainOnceItSettles() = runTest {
    auth.state.value = signedIn
    val viewModel = viewModel()

    viewModel.state.test {
      expectMostRecentItem()
      reports.gate = CompletableDeferred()
      viewModel.changeStream("main", live = true)
      assertEquals(StreamChange("main"), expectMostRecentItem().change)

      // One change at a time.
      viewModel.changeStream("backup", live = true)
      reports.gate?.complete(Unit)
      assertEquals(StreamChange(), expectMostRecentItem().change)
      advanceTimeBy(5_001)
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(listOf("start:d-t-1/main"), reports.changes)
    assertEquals(Triple("person-1", "d-t-1", Duration.ZERO), reports.refreshes.last())
  }

  @Test
  fun changeStream_failure_saysWhy() = runTest {
    auth.state.value = signedIn
    val viewModel = viewModel()
    val cases =
      mapOf(
        ApiError.Http(403, null) to StreamChangeError.SignInAgain,
        ApiError.NotSignedIn to StreamChangeError.SignInAgain,
        ApiError.Http(409, "StreamChangeRefused") to StreamChangeError.Refused,
        ApiError.Offline to StreamChangeError.Offline,
        ApiError.Http(500, null) to StreamChangeError.Failed,
      )

    viewModel.state.test {
      for ((error, expected) in cases) {
        reports.change = ApiResult.Failure(error)
        viewModel.changeStream("main", live = false)
        assertEquals(StreamChange(error = expected), expectMostRecentItem().change)
      }
    }
  }

  @Test
  fun changeStream_signedOut_doesNothing() = runTest {
    viewModel().changeStream("main", live = true)

    assertEquals(emptyList<String>(), reports.changes)
  }

  @Test
  fun failedReport_keepsTheOtherAndSaysWhy() = runTest {
    reports.uplinks = ApiResult.Failure(ApiError.Offline)
    auth.state.value = signedIn
    val viewModel = viewModel()

    viewModel.state.test {
      val state = expectMostRecentItem()
      assertEquals(CacheView(location, fetchedAt), state.location)
      assertEquals(CacheView<DeviceUplinks>(notice = Notice.Offline), state.uplinks)
    }
  }

  @Test
  fun reload_refreshesEvenARecentReport_andShowsProgress() = runTest {
    auth.state.value = signedIn
    val viewModel = viewModel()

    viewModel.state.test {
      expectMostRecentItem()
      reports.gate = CompletableDeferred()
      viewModel.reload()
      viewModel.reload() // Already refreshing: ignored.
      assertEquals(true, expectMostRecentItem().refreshing)
      reports.gate?.complete(Unit)
      assertEquals(false, awaitItem().refreshing)
    }
    assertEquals(
      listOf(DeviceRepository.FRESH_FOR, Duration.ZERO),
      reports.refreshes.map { it.third },
    )
  }

  @Test
  fun signedOut_showsNothingAndCantRefresh() = runTest {
    reports.locationCache.value = Cached(location, "person-1", fetchedAt, null)
    auth.state.value = AuthState.SignedOut()
    val viewModel = viewModel()

    viewModel.state.test {
      assertEquals(
        DeviceDetailState(
          deviceId = "d-t-1",
          location = CacheView(notice = Notice.NotSignedIn),
          uplinks = CacheView(notice = Notice.NotSignedIn),
          streams = CacheView(notice = Notice.NotSignedIn),
        ),
        expectMostRecentItem(),
      )
    }
    viewModel.reload()
    assertEquals(emptyList<Any>(), reports.refreshes)
  }

  @Test
  fun someoneElsesReport_isNotShown() = runTest {
    reports.gate = CompletableDeferred()
    reports.locationCache.value = Cached(location, "person-2", fetchedAt, ApiError.Offline)
    auth.state.value = AuthState.SignedIn(Account("person-1", null))
    val viewModel = viewModel()

    viewModel.state.test {
      assertEquals(CacheView<DeviceLocation>(), expectMostRecentItem().location)
    }
  }

  private companion object {
    val location =
      DeviceLocation(true, null, null, Instant.parse("2026-11-30T11:00:00Z"), null, null, null)
    val uplinks = DeviceUplinks(emptyList(), null)
  }
}
