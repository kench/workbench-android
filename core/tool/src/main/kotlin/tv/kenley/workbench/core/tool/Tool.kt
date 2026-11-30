package tv.kenley.workbench.core.tool

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * A tool, registered with Hilt `@IntoSet` from its own `:feature:tool-*` module (Workbench LLD 3,
 * section 4.1). The Tools tab lists every bound tool and opens its [entryKey].
 */
interface Tool {
  /** Stable ID, for example `sample.counter`. */
  val id: ToolId

  @get:StringRes val title: Int

  @get:StringRes val description: Int

  /** A 24dp vector drawable. */
  @get:DrawableRes val icon: Int

  /** The `@Serializable` key of the tool's first screen. One of the keys [entries] handles. */
  val entryKey: NavKey

  /** Adds the tool's screens to the app's entry provider. */
  fun EntryProviderScope<NavKey>.entries(navigator: Navigator)
}

/** Moves within the current tab's back stack. */
interface Navigator {
  fun navigate(key: NavKey)

  fun back()
}
