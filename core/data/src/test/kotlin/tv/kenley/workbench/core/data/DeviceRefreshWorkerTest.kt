package tv.kenley.workbench.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.auth.AuthState
import tv.kenley.workbench.core.network.ApiError
import tv.kenley.workbench.core.network.ApiResult

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DeviceRefreshWorkerTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val auth = FakeAuthRepository(signedIn)
  private val repository = RecordingDeviceRepository()

  private fun worker(): DeviceRefreshWorker =
    TestListenableWorkerBuilder<DeviceRefreshWorker>(context)
      .setWorkerFactory(
        object : WorkerFactory() {
          override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
          ): ListenableWorker = DeviceRefreshWorker(appContext, workerParameters, auth, repository)
        },
      )
      .build()

  @Test
  fun signedIn_refreshesAnOldCache() = runTest {
    assertEquals(Result.success(), worker().doWork())

    assertEquals(listOf("person-1" to DeviceRepository.FRESH_FOR), repository.refreshes)
  }

  @Test
  fun notSignedIn_doesNothing() = runTest {
    for (state in
      listOf(
        AuthState.SignedOut(),
        AuthState.SignedOut(AuthState.SignedOut.Reason.SessionExpired),
        AuthState.NotConfigured,
      )) {
      auth.state.value = state

      assertEquals(Result.success(), worker().doWork())
    }

    assertEquals(emptyList<Pair<String, *>>(), repository.refreshes)
  }

  @Test
  fun waitsForTheSavedSession() = runTest {
    auth.state.value = AuthState.Loading
    val work = async { worker().doWork() }
    runCurrent()
    assertFalse(work.isCompleted)

    auth.state.value = signedIn

    assertEquals(Result.success(), work.await())
    assertEquals(1, repository.refreshes.size)
  }

  @Test
  fun passingProblems_areRetried() = runTest {
    for (error in listOf(ApiError.Offline, ApiError.Http(429, null), ApiError.Http(503, null))) {
      repository.result = ApiResult.Failure(error)

      assertEquals(error.toString(), Result.retry(), worker().doWork())
    }
  }

  @Test
  fun lastingProblems_areNotRetried() = runTest {
    for (error in
      listOf(
        ApiError.Http(403, "AccessDeniedException"),
        ApiError.BadResponse,
        ApiError.NotSignedIn,
        ApiError.NotConfigured,
      )) {
      repository.result = ApiResult.Failure(error)

      assertEquals(error.toString(), Result.success(), worker().doWork())
    }
  }
}
