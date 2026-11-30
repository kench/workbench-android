package tv.kenley.workbench.core.tool

private val TOOL_ID_PATTERN = Regex("[a-z][a-z0-9-]*(\\.[a-z][a-z0-9-]*)+")

/**
 * A tool's stable ID: dot-separated lowercase segments, such as `sample.counter`. It is stored
 * (recents, dashboard layout), so it never changes once a tool ships.
 */
@JvmInline
value class ToolId(val value: String) {
  init {
    require(TOOL_ID_PATTERN.matches(value)) {
      "Tool IDs look like \"sample.counter\", not \"$value\""
    }
  }

  override fun toString(): String = value
}
