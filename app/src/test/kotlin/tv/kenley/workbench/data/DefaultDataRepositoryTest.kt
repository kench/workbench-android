package tv.kenley.workbench.data

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultDataRepositoryTest {
  @Test
  fun data_emitsSampleList() = runTest {
    assertEquals(listOf(listOf("Android")), DefaultDataRepository().data.toList())
  }
}
