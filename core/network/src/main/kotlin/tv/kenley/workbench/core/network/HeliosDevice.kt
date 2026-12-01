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
) {
  enum class Role {
    Scanner,
    Transcoder,
    /** A role this version of the app doesn't know yet. */
    Unknown,
  }
}
