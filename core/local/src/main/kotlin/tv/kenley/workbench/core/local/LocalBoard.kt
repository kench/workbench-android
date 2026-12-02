package tv.kenley.workbench.core.local

import java.net.InetAddress

/**
 * A Helios board serving its console and local Control API on this network (Helios LLD 13).
 *
 * @property name the board's short name, such as `pocket`.
 * @property host its mDNS hostname, such as `helios-pocket.local`.
 * @property addresses where it answers now. They can change, so they're never stored.
 */
data class LocalBoard(
  val name: String,
  val host: String,
  val port: Int,
  val addresses: List<InetAddress>,
)

/** The DNS-SD type boards announce (Helios's `dist/avahi/helios-console.service`). */
internal const val SERVICE_TYPE = "_helios._tcp"

private const val INSTANCE_PREFIX = "Helios console on "
private const val HOST_PREFIX = "helios-"
private val HOSTNAME = Regex("helios-[a-z0-9]+(-[a-z0-9]+)*")

/**
 * The board's hostname (without `.local`) from its DNS-SD instance name, `Helios console on
 * helios-<name>`, or null for anything else. Avahi adds ` #2` when two instances share a name.
 */
internal fun boardHostname(instanceName: String): String? =
  instanceName
    .takeIf { it.startsWith(INSTANCE_PREFIX) }
    ?.removePrefix(INSTANCE_PREFIX)
    ?.substringBefore(' ')
    ?.takeIf { HOSTNAME.matches(it) }

/** A board from its hostname and what DNS-SD resolved. */
internal fun localBoard(hostname: String, port: Int, addresses: List<InetAddress>) =
  LocalBoard(
    name = hostname.removePrefix(HOST_PREFIX),
    host = "$hostname.local",
    port = port,
    addresses = addresses,
  )
