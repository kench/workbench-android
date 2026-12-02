package tv.kenley.workbench.core.local

import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Dns

/**
 * The boards discovery has found in this process, by host. Phones don't all resolve `.local` names,
 * so connections to a board use the address discovery found.
 */
@Singleton
class KnownBoards @Inject constructor() {
  private val boards = ConcurrentHashMap<String, LocalBoard>()

  fun remember(found: List<LocalBoard>) {
    found.filter { it.addresses.isNotEmpty() }.forEach { boards[it.host] = it }
  }

  fun byHost(host: String): LocalBoard? = boards[host]
}

/** Looks boards up in [known] first, so `helios-<name>.local` works without system mDNS. */
internal class LocalDns(private val known: KnownBoards, private val fallback: Dns = Dns.SYSTEM) :
  Dns {
  override fun lookup(hostname: String): List<InetAddress> =
    known.byHost(hostname)?.addresses ?: fallback.lookup(hostname)
}
