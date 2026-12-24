package n7.ad2.companion.server

import java.net.NetworkInterface
import java.net.SocketException

/** Asks the system itself: ConnectivityManager says nothing about the hotspot and the USB tethering of the phone. */
internal actual fun readNetworks(): List<Network> = try {
    NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        .filter { it.isUp && !it.isLoopback }
        .map { network ->
            val addresses = network.inetAddresses.toList().mapNotNull { it.hostAddress }
            Network(LanAddress.kindOf(network.name, addresses), addresses)
        }
} catch (_: SocketException) {
    emptyList()
}
