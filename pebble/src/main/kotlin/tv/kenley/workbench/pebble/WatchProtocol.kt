package tv.kenley.workbench.pebble

import java.util.UUID

/**
 * The watch app's AppMessages, as kench/workbench-pebble's PROTOCOL.md sets them out. The keys are
 * numbered in its package.json; these must stay the same numbers.
 */
internal object WatchProtocol {
  /** The watch app's UUID. */
  val APP: UUID = UUID.fromString("6737f749-7f2f-467b-8a8b-455d0c01a139")

  const val COMMAND = 0u
  const val DEVICE_ID = 1u
  const val STREAM_ID = 2u
  const val INDEX = 3u
  const val COUNT = 4u
  const val LABEL = 5u
  const val STATE = 6u
  const val WANTED_LIVE = 7u
  const val STATUS = 8u

  const val COMMAND_LIST = 1
  const val COMMAND_START = 2
  const val COMMAND_STOP = 3

  const val STATE_STOPPED = 0
  const val STATE_STARTING = 1
  const val STATE_LIVE = 2
  const val STATE_TROUBLE = 3
  const val STATE_UNKNOWN = 4

  /** The watch keeps this many streams. */
  const val MAX_STREAMS = 16
}
