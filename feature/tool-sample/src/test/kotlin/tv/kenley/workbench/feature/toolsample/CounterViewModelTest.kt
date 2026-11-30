package tv.kenley.workbench.feature.toolsample

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tv.kenley.workbench.core.testing.MainDispatcherRule

class CounterViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()
  @get:Rule val folder = TemporaryFolder()

  @Test
  fun actions_changeTheCount() = runTest {
    val viewModel = CounterViewModel(CounterRepository(testDataStore(folder, backgroundScope)))

    viewModel.count.test {
      assertEquals(0, awaitItem())
      viewModel.increment()
      assertEquals(1, awaitItem())
      viewModel.decrement()
      assertEquals(0, awaitItem())
      viewModel.decrement()
      assertEquals(-1, awaitItem())
      viewModel.reset()
      assertEquals(0, awaitItem())
    }
  }
}
