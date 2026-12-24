package n7.ad2.companion.server

import java.net.ServerSocket
import java.net.Socket
import kotlin.time.Duration

internal actual fun listenOn(port: Int): Listener = JvmListener(ServerSocket(port))

internal class JvmListener(private val socket: ServerSocket) : Listener {
    override val port: Int get() = socket.localPort
    override fun accept(): Connection = JvmConnection(socket.accept())
    override fun close() = socket.close()
}

private class JvmConnection(private val socket: Socket) : Connection {

    override val localHost: String get() = socket.localAddress.hostAddress.orEmpty()
    override val localPort: Int get() = socket.localPort

    override fun sendAtOnce() {
        socket.tcpNoDelay = true
    }

    override fun setReadTimeout(timeout: Duration) {
        socket.soTimeout = timeout.inWholeMilliseconds.toInt()
    }

    override fun read(buffer: ByteArray, offset: Int, count: Int): Int = socket.getInputStream().read(buffer, offset, count)
    override fun write(bytes: ByteArray) = socket.getOutputStream().write(bytes)
    override fun shutdownOutput() = socket.shutdownOutput()
    override fun close() = socket.close()
}
