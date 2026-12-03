package tv.kenley.workbench.core.card

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val LAYOUT_KEY = stringPreferencesKey("dashboard.layout")
private val json = Json { ignoreUnknownKeys = true }
private val serializer = ListSerializer(CardInstance.serializer())

/**
 * The dashboard's cards in order (Workbench LLD 3, section 2.2), kept as JSON in the app's
 * Preferences DataStore: a small, ordered document that needs no Proto DataStore of its own.
 */
@Singleton
class DashboardLayout @Inject constructor(private val store: DataStore<Preferences>) {
  /** The saved cards, or null if the layout was never changed (or can't be read). */
  val cards: Flow<List<CardInstance>?> = store.data.map { it[LAYOUT_KEY]?.let(::decode) }

  /** Saves [change] applied to the saved cards, or to [defaults] if there are none yet. */
  suspend fun edit(
    defaults: List<CardInstance>,
    change: (List<CardInstance>) -> List<CardInstance>,
  ) {
    store.edit { preferences ->
      val cards = preferences[LAYOUT_KEY]?.let(::decode) ?: defaults
      preferences[LAYOUT_KEY] = json.encodeToString(serializer, change(cards))
    }
  }
}

private fun decode(saved: String): List<CardInstance>? =
  try {
    json.decodeFromString(serializer, saved)
  } catch (expected: SerializationException) {
    null
  } catch (expected: IllegalArgumentException) {
    null
  }

/** [card] added at the end. */
fun List<CardInstance>.adding(card: CardInstance) = this + card

/** Without the card [instanceId]. */
fun List<CardInstance>.removing(instanceId: String) = filterNot { it.instanceId == instanceId }

/**
 * The card [instanceId] moved [by] places among the cards [visible] (cards of unknown types stay
 * where they are), clamped to the ends.
 */
fun List<CardInstance>.moving(
  instanceId: String,
  by: Int,
  visible: (CardInstance) -> Boolean = { true },
): List<CardInstance> {
  val shown = indices.filter { visible(this[it]) }
  val from = shown.indexOfFirst { this[it].instanceId == instanceId }
  val to = if (from < 0) from else (from + by).coerceIn(0, shown.lastIndex)
  if (to == from) return this
  val reordered = shown.map { this[it] }.toMutableList()
  reordered.add(to, reordered.removeAt(from))
  val result = toMutableList()
  shown.forEachIndexed { slot, index -> result[index] = reordered[slot] }
  return result
}

/** The card [instanceId] with [change] applied. */
fun List<CardInstance>.changing(instanceId: String, change: (CardInstance) -> CardInstance) = map {
  if (it.instanceId == instanceId) change(it) else it
}
