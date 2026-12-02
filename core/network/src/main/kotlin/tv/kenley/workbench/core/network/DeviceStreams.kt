package tv.kenley.workbench.core.network

import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A device's streams, as `ListStreams` reports them. */
@Serializable data class DeviceStreams(val streams: List<HeliosStream>)

/**
 * One stream: what's been asked of it and what the device reports.
 *
 * @property wantedLive whether it's been asked to be live.
 * @property state what the device reports, or null before it has.
 * @property since when [state] began.
 * @property source the reported source, or the desired one before a report.
 * @property destination where it sends to, as `scheme://host:port` only: the query can hold a
 *   passphrase, so it's dropped before anything is cached or shown.
 * @property fps the encoder's frame rate while it runs.
 * @property activeLinks active links of an SRTLA destination.
 */
@Serializable
data class HeliosStream(
  val id: String,
  val wantedLive: Boolean,
  val state: State?,
  @Serializable(with = InstantSerializer::class) val since: Instant?,
  val source: StreamSource?,
  val profile: String?,
  val destination: String?,
  val bitrateKbps: Int?,
  val fps: Double?,
  val activeLinks: Int?,
  val lastError: String?,
  val recording: Recording?,
) {
  enum class State {
    Stopped,
    WaitingForInput,
    Starting,
    Live,
    Reconnecting,
    Failed,
    /** A state this version of the app doesn't know yet. */
    Unknown,
  }

  enum class Recording {
    Off,
    Idle,
    Recording,
    Unavailable,
    DiskFull,
    Error,
    Unknown,
  }
}

/** Where a stream's video comes from. */
@Serializable
sealed interface StreamSource {
  /** A USB camera, by its `usb:` port or `vendor:product:serial` selector. */
  @Serializable @SerialName("camera") data class Camera(val video: String) : StreamSource

  /** An RTMP ingest, such as `ingest-1`. */
  @Serializable @SerialName("rtmp") data class Rtmp(val key: String) : StreamSource

  /** The test pattern, `WIDTHxHEIGHT` when set. */
  @Serializable @SerialName("test") data class Test(val size: String?) : StreamSource

  /** A kind this version of the app doesn't know yet. */
  @Serializable @SerialName("unknown") data object Unknown : StreamSource
}
