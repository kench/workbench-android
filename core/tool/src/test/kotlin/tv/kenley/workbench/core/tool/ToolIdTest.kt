package tv.kenley.workbench.core.tool

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ToolIdTest {
  @Test
  fun validId_isKept() {
    assertEquals("sample.counter", ToolId("sample.counter").value)
    assertEquals("helios.stream-check2", ToolId("helios.stream-check2").toString())
  }

  @Test
  fun singleSegment_isRejected() {
    assertThrows(IllegalArgumentException::class.java) { ToolId("counter") }
  }

  @Test
  fun uppercase_isRejected() {
    assertThrows(IllegalArgumentException::class.java) { ToolId("Sample.Counter") }
  }

  @Test
  fun emptySegment_isRejected() {
    assertThrows(IllegalArgumentException::class.java) { ToolId("sample..counter") }
  }
}
