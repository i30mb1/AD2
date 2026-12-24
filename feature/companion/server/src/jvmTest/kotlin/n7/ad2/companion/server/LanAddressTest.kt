package n7.ad2.companion.server

import com.google.common.truth.Truth.assertThat
import n7.ad2.companion.server.Network.Kind
import org.junit.Test

internal class LanAddressTest {

    @Test
    fun `nothing to show without a local network`() {
        assertThat(LanAddress.choose(emptyList())).isNull()
        assertThat(LanAddress.choose(listOf(Network(Kind.WIFI, emptyList())))).isNull()
    }

    @Test
    fun `never a VPN or the cellular network`() {
        val networks = listOf(Network(Kind.VPN, listOf("10.8.0.2")), Network(Kind.CELLULAR, listOf("10.20.30.40")))

        assertThat(LanAddress.choose(networks)).isNull()
        assertThat(LanAddress.choose(networks + Network(Kind.WIFI, listOf("192.168.1.15")))).isEqualTo("192.168.1.15")
    }

    @Test
    fun `wifi, then ethernet, then usb, then the hotspot, then the unknown`() {
        val networks = listOf(
            Network(Kind.OTHER, listOf("192.168.5.1")),
            Network(Kind.HOTSPOT, listOf("192.168.43.1")),
            Network(Kind.USB, listOf("192.168.42.129")),
            Network(Kind.ETHERNET, listOf("10.0.0.7")),
            Network(Kind.WIFI, listOf("172.16.4.4")),
        )

        val chosen = networks.indices.map { LanAddress.choose(networks.dropLast(it)) }

        assertThat(chosen).containsExactly("172.16.4.4", "10.0.0.7", "192.168.42.129", "192.168.43.1", "192.168.5.1").inOrder()
    }

    @Test
    fun `a private address beats a public one of a better network`() {
        val networks = listOf(Network(Kind.WIFI, listOf("93.184.216.34")), Network(Kind.USB, listOf("192.168.42.129")))

        assertThat(LanAddress.choose(networks)).isEqualTo("192.168.42.129")
        assertThat(LanAddress.choose(networks.take(1))).isEqualTo("93.184.216.34")
    }

    @Test
    fun `172 is private only from 16 to 31`() {
        val usb = Network(Kind.USB, listOf("172.31.0.2"))

        assertThat(LanAddress.choose(listOf(Network(Kind.WIFI, listOf("172.32.0.1")), usb))).isEqualTo("172.31.0.2")
    }

    @Test
    fun `addresses no computer can open are skipped`() {
        val unusable = listOf("fe80::1", "2a00:1450::5", "169.254.10.1", "127.0.0.1", "0.0.0.0", "192.0.0.4", "", "wlan0")

        assertThat(LanAddress.choose(listOf(Network(Kind.WIFI, unusable)))).isNull()
        assertThat(LanAddress.choose(listOf(Network(Kind.WIFI, unusable + "192.168.1.15")))).isEqualTo("192.168.1.15")
    }

    @Test
    fun `kind by the name of the interface`() {
        val kinds = mapOf(
            "wlan0" to Kind.WIFI,
            "wlan1" to Kind.WIFI,
            "ap0" to Kind.HOTSPOT,
            "swlan0" to Kind.HOTSPOT,
            "softap0" to Kind.HOTSPOT,
            "rndis0" to Kind.USB,
            "usb0" to Kind.USB,
            "ncm0" to Kind.USB,
            "eth0" to Kind.ETHERNET,
            "tun0" to Kind.VPN,
            "ppp0" to Kind.VPN,
            "wg0" to Kind.VPN,
            "ipsec1" to Kind.VPN,
            "rmnet_data1" to Kind.CELLULAR,
            "v4-rmnet_data1" to Kind.CELLULAR,
            "ccmni0" to Kind.CELLULAR,
            "bt-pan" to Kind.OTHER,
            "p2p0" to Kind.OTHER,
        )

        assertThat(kinds.keys.associateWith { LanAddress.kindOf(it, listOf("192.168.1.15")) }).isEqualTo(kinds)
    }

    @Test
    fun `kind by the name of the interface on the iPhone`() {
        val kinds = mapOf(
            "en0" to Kind.WIFI,
            "en2" to Kind.ETHERNET,
            "bridge100" to Kind.HOTSPOT,
            "pdp_ip0" to Kind.CELLULAR,
            "utun3" to Kind.VPN,
            "ipsec0" to Kind.VPN,
            "ppp0" to Kind.VPN,
            "awdl0" to Kind.OTHER,
            "llw0" to Kind.OTHER,
        )

        assertThat(kinds.keys.associateWith(LanAddress::kindOfApple)).isEqualTo(kinds)
    }

    @Test
    fun `the usual address of a hotspot tells it from wifi`() {
        assertThat(LanAddress.kindOf("wlan0", listOf("fe80::1", "192.168.43.1"))).isEqualTo(Kind.HOTSPOT)
    }

    @Test
    fun `reads the networks of this device without the loopback`() {
        val addresses = LanAddress.read().flatMap { it.addresses }

        assertThat(addresses).doesNotContain("127.0.0.1")
    }
}
