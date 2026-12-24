package n7.ad2.companion.server

/** A network the phone is in, with the addresses the phone has there. */
data class Network(val kind: Kind, val addresses: List<String>) {

    /** In the order of the choice. */
    enum class Kind { WIFI, ETHERNET, USB, HOTSPOT, OTHER, VPN, CELLULAR }
}

/** Which address of the phone to open on the computer. */
object LanAddress {

    /** The address the phone always has in its own hotspot on older systems, also when the interface is called wlan0. */
    private const val HOTSPOT_ADDRESS = "192.168.43.1"

    private val kindNames = listOf(
        Network.Kind.CELLULAR to Regex("rmnet|r_rmnet|ccmni|pdp|seth|clat|v4-rmnet|v4-ccmni"),
        Network.Kind.VPN to Regex("tun|ppp|wg|tap|ipsec|utun|tailscale"),
        Network.Kind.HOTSPOT to Regex("ap\\d|swlan|softap"),
        Network.Kind.USB to Regex("rndis|usb|ncm"),
        Network.Kind.ETHERNET to Regex("eth"),
        Network.Kind.WIFI to Regex("wlan"),
    )

    /** @return the IPv4 address to show, null when the phone is in no local network */
    fun choose(networks: List<Network>): String? = networks
        .filter { it.kind != Network.Kind.VPN && it.kind != Network.Kind.CELLULAR }
        .sortedBy { it.kind }
        .flatMap { it.addresses }
        .filter(::isUsable)
        .minByOrNull { if (isPrivate(it)) 0 else 1 }

    fun kindOf(interfaceName: String, addresses: List<String>): Network.Kind = when {
        HOTSPOT_ADDRESS in addresses -> Network.Kind.HOTSPOT
        else -> kindNames.firstOrNull { (_, name) -> name.matchesAt(interfaceName) }?.first ?: Network.Kind.OTHER
    }

    /** On the iPhone: Wi-Fi is always en0, the other en are cables. */
    fun kindOfApple(interfaceName: String): Network.Kind = when {
        interfaceName == "en0" -> Network.Kind.WIFI
        interfaceName.startsWith("en") -> Network.Kind.ETHERNET
        interfaceName.startsWith("bridge") -> Network.Kind.HOTSPOT
        interfaceName.startsWith("pdp_ip") -> Network.Kind.CELLULAR
        interfaceName.startsWith("utun") || interfaceName.startsWith("ipsec") || interfaceName.startsWith("ppp") -> Network.Kind.VPN
        else -> Network.Kind.OTHER
    }

    fun read(): List<Network> = readNetworks()

    private fun Regex.matchesAt(name: String): Boolean = find(name)?.range?.first == 0

    /** Not the loopback, not an address without DHCP, not the inner address of an IPv6-only network. */
    private fun isUsable(address: String): Boolean {
        val bytes = ipv4(address) ?: return false
        return when (bytes[0]) {
            0, 127 -> false
            169 -> bytes[1] != 254
            192 -> bytes[1] != 0 || bytes[2] != 0
            else -> true
        }
    }

    private fun isPrivate(address: String): Boolean {
        val bytes = ipv4(address) ?: return false
        return bytes[0] == 10 || bytes[0] == 192 && bytes[1] == 168 || bytes[0] == 172 && bytes[1] in 16..31
    }
}

/** The networks that are on now, without the phone itself. */
internal expect fun readNetworks(): List<Network>

/** The four numbers of an IPv4 address, null when [text] is something else. */
internal fun ipv4(text: String): List<Int>? {
    val numbers = text.split('.').mapNotNull { part ->
        part.takeIf { it.length in 1..3 && it.all { char -> char in '0'..'9' } }?.toInt()?.takeIf { it <= 255 }
    }
    return numbers.takeIf { it.size == 4 && text.count { char -> char == '.' } == 3 }
}
