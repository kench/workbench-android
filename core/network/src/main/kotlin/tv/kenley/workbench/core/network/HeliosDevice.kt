package tv.kenley.workbench.core.network

import java.time.Instant

/** A Helios device, as the dashboard shows it. */
data class HeliosDevice(
  val id: String,
  val thingName: String,
  val role: Role,
  val enabled: Boolean,
  /** Whether it's connected to AWS IoT now. Null when the cloud doesn't know. */
  val connected: Boolean?,
  val connectionChangedAt: Instant?,
  val heliosVersion: String?,
  /** Its name for people, if it has one: a label, not an identifier (two devices may share one). */
  val name: String? = null,
) {
  /** What to call it: its name, or its thing name when it has none. */
  val label: String
    get() = name ?: thingName

  enum class Role {
    Scanner,
    Transcoder,
    /** A role this version of the app doesn't know yet. */
    Unknown,
  }
}
