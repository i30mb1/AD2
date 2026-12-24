@file:OptIn(ExperimentalForeignApi::class)

package n7.ad2.companion.server

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.posix.AF_INET
import platform.posix.IFF_LOOPBACK
import platform.posix.IFF_UP
import platform.posix.sockaddr_in

internal actual fun readNetworks(): List<Network> = memScoped {
    val first = alloc<CPointerVar<ifaddrs>>()
    if (getifaddrs(first.ptr) != 0) return emptyList()
    val found = mutableListOf<Pair<String, String>>()
    var next: CPointer<ifaddrs>? = first.value
    while (next != null) {
        val network = next.pointed
        val flags = network.ifa_flags.toInt()
        val address = network.ifa_addr
        if (address != null && address.pointed.sa_family.toInt() == AF_INET && flags and IFF_UP != 0 && flags and IFF_LOOPBACK == 0) {
            found += network.ifa_name!!.toKString() to ipv4Text(address.reinterpret<sockaddr_in>().pointed.sin_addr.s_addr)
        }
        next = network.ifa_next
    }
    freeifaddrs(first.value)
    found.groupBy({ it.first }, { it.second }).map { (name, addresses) -> Network(LanAddress.kindOfApple(name), addresses) }
}

/** @param address as the network has it: the first number is the lowest byte */
internal fun ipv4Text(address: UInt): String = (0..3).joinToString(".") { (address shr it * 8 and 0xFFu).toString() }
