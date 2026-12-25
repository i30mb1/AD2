package n7.ad2.sockets

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.IOException
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertThrows
import org.junit.Test

internal class SocketsTest {

    @Test(timeout = 10_000)
    fun `what one side writes the other reads`() {
        for (address in listOf(null, "127.0.0.1", "::")) {
            val listener = listenOn(0, address)
            val server = thread {
                val client = listener.accept()
                val reader = ConnectionReader(client)
                client.write(reader.read(5)!!.reversedArray())
                client.close()
            }

            val connection = connectTo("127.0.0.1", listener.port, 5.seconds)
            connection.sendAtOnce()
            connection.watch()
            connection.write("hello".encodeToByteArray())
            val reader = ConnectionReader(connection)
            val answer = generateSequence { reader.read().takeIf { it >= 0 }?.toChar() }.joinToString("")

            assertWithMessage("$address").that(answer).isEqualTo("olleh")
            server.join()
            connection.close()
            listener.close()
        }
    }

    @Test(timeout = 20_000)
    fun `nobody there is an IOException and not a crash`() {
        val closedPort = ServerSocket(0).use { it.localPort }

        assertThrows(IOException::class.java) { connectTo("127.0.0.1", closedPort, 5.seconds) }
        assertThrows(IOException::class.java) { connectTo("no-such-phone.invalid", 80, 5.seconds) }
        for (port in listOf(-1, 0, 99_999)) assertThrows(IOException::class.java) { connectTo("127.0.0.1", port, 5.seconds) }
    }

    @Test(timeout = 10_000)
    fun `a closed listener lets its thread go`() {
        val listener = listenOn(0)
        var failure: Exception? = null
        val waiting = thread {
            try {
                listener.accept()
            } catch (e: IOException) {
                failure = e
            }
        }
        Thread.sleep(100)

        listener.close()
        waiting.join()

        assertThat(failure).isNotNull()
    }
}
