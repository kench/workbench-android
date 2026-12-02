package tv.kenley.workbench.core.network

import java.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Where a device is, as its GPS module last reported (`GetDeviceLocation`). This is the device's
 * exact position: keep it out of logs.
 *
 * @property gpsRunning whether gpsd is running on the device.
 * @property fix the current fix, or null while there's none.
 * @property lastFix the last fix before it was lost, while [fix] is null.
 * @property since when the fix last appeared or was lost.
 */
@Serializable
data class DeviceLocation(
  val gpsRunning: Boolean,
  val fix: GpsFix?,
  val lastFix: GpsFix?,
  @Serializable(with = InstantSerializer::class) val since: Instant,
  val satellitesUsed: Int?,
  val satellitesVisible: Int?,
  @Serializable(with = InstantSerializer::class) val reportedAt: Instant?,
)

/** A GPS fix. Fields the receiver didn't report are null. */
@Serializable
data class GpsFix(
  val mode: Mode,
  @Serializable(with = InstantSerializer::class) val time: Instant?,
  val latitude: Double?,
  val longitude: Double?,
  val altitudeM: Double?,
  val speedMps: Double?,
  /** About 95% confidence. */
  val horizontalErrorM: Double?,
) {
  enum class Mode {
    TwoD,
    ThreeD,
    /** A mode this version of the app doesn't know yet. */
    Unknown,
  }
}

/** A device's network interfaces, as its net module last reported (`GetDeviceUplinks`). */
@Serializable
data class DeviceUplinks(
  val uplinks: List<Uplink>,
  @Serializable(with = InstantSerializer::class) val reportedAt: Instant?,
)

/**
 * One network interface.
 *
 * @property kind ethernet, wifi, cellular, virtual or other. New kinds may be added.
 * @property operState the kernel's state, for example up, down or dormant.
 * @property bonds what each running SRTLA bond does with it.
 * @property publicAddress its public IPv4 address. Personal data (it locates the connection): show
 *   it, but keep it out of logs.
 * @property publicAddressError why the device couldn't check [publicAddress] last time.
 */
@Serializable
data class Uplink(
  val name: String,
  val kind: String,
  val operState: String,
  val carrier: Boolean?,
  val ipv4: List<String>,
  val wifiSsid: String?,
  val wifiSignalDbm: Int?,
  val bonds: List<Bond>,
  val sharesPublicAddressWith: List<String>,
  // Defaults, so reports cached before these fields existed still read back.
  val publicAddress: String? = null,
  val publicAddressError: String? = null,
) {
  @Serializable
  data class Bond(val output: String, val state: State) {
    enum class State {
      Bonded,
      /** Held back because a better uplink shares its public address. */
      Standby,
      Unknown,
    }
  }
}

/** ISO 8601, so cached reports read back exactly. */
internal object InstantSerializer : KSerializer<Instant> {
  override val descriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

  override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())

  override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}
