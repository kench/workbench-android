package tv.kenley.workbench.core.card

import java.util.UUID
import kotlinx.serialization.Serializable

/**
 * A card placed on the dashboard (Workbench LLD 3, section 2.2). [typeId] is kept as a string so a
 * card whose type an update removed stays in the saved layout, hidden, and comes back on a
 * downgrade.
 */
@Serializable
data class CardInstance(
  val instanceId: String,
  val typeId: String,
  val params: Map<String, String> = emptyMap(),
  val size: CardSize,
  val pinnedToGlance: Boolean = false,
) {
  companion object {
    /** A new card from [template] at [size]. */
    fun of(template: CardTemplate, size: CardSize) =
      CardInstance(
        instanceId = UUID.randomUUID().toString(),
        typeId = template.typeId.value,
        params = template.params,
        size = size,
      )
  }
}

/** The size a new card of [type] gets: medium where it can be, else its smallest. */
fun defaultSize(type: CardType<*>): CardSize =
  if (CardSize.Medium in type.sizes) CardSize.Medium else type.sizes.min()
