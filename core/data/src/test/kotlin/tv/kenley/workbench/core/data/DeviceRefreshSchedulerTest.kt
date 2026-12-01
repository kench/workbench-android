package tv.kenley.workbench.core.data

import android.content.Context
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.auth.Account
import tv.kenley.workbench.core.auth.AuthState

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DeviceRefreshSchedulerTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val auth = FakeAuthRepository(AuthState.Loading)
  private val scheduler = DeviceRefreshScheduler(context, auth)
  private val process =
    object : LifecycleOwner {
      override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }

  @Before
  fun setUp() {
    WorkManagerTestInitHelper.initializeTestWorkManager(
      context,
      Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
    )
  }

  private fun states(name: String): List<WorkInfo.State> =
    WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().map { it.state }

  @Test
  fun periodicRefresh_runsWhileSignedIn() = runTest {
    backgroundScope.launch { scheduler.schedule() }
    runCurrent()
    assertEquals(emptyList<WorkInfo.State>(), states(DeviceRefreshScheduler.PERIODIC))

    auth.state.value = signedIn
    runCurrent()
    val info =
      WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork(DeviceRefreshScheduler.PERIODIC)
        .get()
        .single()
    assertEquals(WorkInfo.State.ENQUEUED, info.state)
    assertEquals(
      DeviceRefreshScheduler.EVERY.toMillis(),
      info.periodicityInfo?.repeatIntervalMillis,
    )
    assertTrue(info.constraints.requiredNetworkType == NetworkType.CONNECTED)

    // A new name is the same session: the schedule stays.
    auth.state.value = AuthState.SignedIn(Account("person-1", "New name"))
    runCurrent()
    assertEquals(listOf(WorkInfo.State.ENQUEUED), states(DeviceRefreshScheduler.PERIODIC))
  }

  @Test
  fun signingOutOrExpiring_cancelsTheRefresh() = runTest {
    for (end in
      listOf(
        AuthState.SignedOut(),
        AuthState.SignedOut(AuthState.SignedOut.Reason.SessionExpired),
      )) {
      auth.state.value = signedIn
      val job = backgroundScope.launch { scheduler.schedule() }
      runCurrent()
      scheduler.onStart(process)

      auth.state.value = end
      runCurrent()

      assertEquals(listOf(WorkInfo.State.CANCELLED), states(DeviceRefreshScheduler.PERIODIC))
      assertEquals(listOf(WorkInfo.State.CANCELLED), states(DeviceRefreshScheduler.NOW))
      job.cancel()
    }
  }

  @Test
  fun foreground_refreshesOnceWhenSignedInOrLoading() {
    scheduler.onStart(process) // Loading.
    scheduler.onStart(process) // Already waiting: kept.

    val info =
      WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork(DeviceRefreshScheduler.NOW)
        .get()
        .single()
    assertEquals(WorkInfo.State.ENQUEUED, info.state)
    assertTrue(info.constraints.requiredNetworkType == NetworkType.CONNECTED)
  }

  @Test
  fun foreground_whenSignedOut_doesNothing() {
    for (state in listOf(AuthState.SignedOut(), AuthState.NotConfigured)) {
      auth.state.value = state

      scheduler.onStart(process)
    }

    assertEquals(emptyList<WorkInfo.State>(), states(DeviceRefreshScheduler.NOW))
  }
}
