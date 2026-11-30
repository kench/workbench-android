package tv.kenley.workbench.core.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainDispatcherRuleTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  @Test
  fun main_runsOnTheTestDispatcher() = runTest {
    var ran = false
    withContext(Dispatchers.Main) { launch { ran = true } }
    assertTrue(ran)
  }
}
