package tv.kenley.workbench.feature.toolsample

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CounterRepositoryTest {
  @get:Rule val folder = TemporaryFolder()

  @Test
  fun count_startsAtZeroAndFollowsChanges() = runTest {
    val repository = CounterRepository(testDataStore(folder, backgroundScope))

    repository.count.test {
      assertEquals(0, awaitItem())
      repository.add(1)
      assertEquals(1, awaitItem())
      repository.add(-3)
      assertEquals(-2, awaitItem())
      repository.reset()
      assertEquals(0, awaitItem())
    }
  }
}
