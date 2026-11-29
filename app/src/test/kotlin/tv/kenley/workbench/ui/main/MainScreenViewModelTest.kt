package tv.kenley.workbench.ui.main

import app.cash.turbine.test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tv.kenley.workbench.data.DataRepository

@OptIn(ExperimentalCoroutinesApi::class)
class MainScreenViewModelTest {
  @Before
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun uiState_initiallyLoading() = runTest {
    val viewModel = MainScreenViewModel(FakeDataRepository(flow {}))
    assertEquals(MainScreenUiState.Loading, viewModel.uiState.first())
  }

  @Test
  fun uiState_whenDataArrives_isSuccess() = runTest {
    val viewModel = MainScreenViewModel(FakeDataRepository(flow { emit(listOf("Sample")) }))
    viewModel.uiState.test {
      assertEquals(MainScreenUiState.Success(listOf("Sample")), awaitItem())
    }
  }

  @Test
  fun uiState_whenRepositoryFails_isError() = runTest {
    val failure = IllegalStateException("boom")
    val viewModel = MainScreenViewModel(FakeDataRepository(flow { throw failure }))
    viewModel.uiState.test {
      val state = awaitItem()
      assertTrue(state is MainScreenUiState.Error)
      assertEquals(failure, (state as MainScreenUiState.Error).throwable)
    }
  }
}

private class FakeDataRepository(override val data: Flow<List<String>>) : DataRepository
