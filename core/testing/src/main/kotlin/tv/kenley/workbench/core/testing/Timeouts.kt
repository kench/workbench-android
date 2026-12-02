package tv.kenley.workbench.core.testing

/**
 * How long a UI test waits for work on real background threads, such as DataStore, Room or the
 * token store under Robolectric. Compose's default of 1 second isn't enough on a busy CI runner.
 */
const val BACKGROUND_WORK_TIMEOUT_MILLIS = 10_000L
