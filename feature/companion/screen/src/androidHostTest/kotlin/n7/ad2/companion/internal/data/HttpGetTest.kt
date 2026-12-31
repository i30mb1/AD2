package n7.ad2.companion.internal.data

import com.google.common.truth.Truth.assertThat
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import n7.ad2.companion.api.BadAnswer
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test

internal class HttpGetTest {

    private val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
    private val address = "http://${server.inetAddress.hostAddress}:${server.localPort}/api/players/302214028"

    private fun answer(status: String, body: String) = thread {
        server.accept().use { socket ->
            val request = socket.getInputStream().bufferedReader()
            while (request.readLine().isNotEmpty()) Unit
            socket.getOutputStream().write("HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
        }
    }

    @After
    fun close() = server.close()

    @Test
    fun `the text behind an address`() {
        answer("200 OK", """{"win":1}""")
        assertThat(httpGet(address)).isEqualTo("""{"win":1}""")
    }

    // the system itself writes the whole address into the error
    @Test
    fun `a refusal says its number and keeps the one of the player`() {
        answer("429 Too Many Requests", "")
        val refusal = assertThrows(BadAnswer::class.java) { httpGet(address) }
        assertThat(refusal.status).isEqualTo(429)
        assertThat("$refusal ${refusal.cause}").doesNotContain("302214028")
    }
}
