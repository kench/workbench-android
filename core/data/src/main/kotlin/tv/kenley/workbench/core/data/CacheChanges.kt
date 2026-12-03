package tv.kenley.workbench.core.data

import javax.inject.Inject

/**
 * Told whenever the cache changes, for example to redraw home screen widgets. Bind with `@IntoSet`.
 */
fun interface CacheListener {
  suspend fun cacheChanged()
}

/** Tells every [CacheListener] that the cache changed. */
class CacheChanges
@Inject
constructor(private val listeners: Set<@JvmSuppressWildcards CacheListener>) {
  suspend fun changed() {
    listeners.forEach { it.cacheChanged() }
  }
}
