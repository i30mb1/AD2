package n7.ad2.sockets

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.time.Duration
import okio.IOException

private const val WAITING_CLIENTS = 50

actual fun listenOn(port: Int, address: String?): Listener =
    JvmListener(if (address == null) ServerSocket(port) else ServerSocket(port, WAITING_CLIENTS, InetAddress.getByName(address)))

actual fun connectTo(host: String, port: Int, timeout: Duration): Connection {
    if (port !in 1..0xFFFF) throw IOException("no port $port")
    val socket = Socket()
    try {
        socket.connect(InetSocketAddress(InetAddress.getByName(host), port), timeout.inWholeMilliseconds.toInt())
        return JvmConnection(socket)
    } catch (e: IOException) {
        socket.close()
        throw e
    }
}

class JvmListener(private val socket: ServerSocket) : Listener {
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

    override fun watch() {
        socket.keepAlive = true
    }

    override fun setReadTimeout(timeout: Duration) {
        socket.soTimeout = timeout.inWholeMilliseconds.toInt()
    }

    override fun read(buffer: ByteArray, offset: Int, count: Int): Int = socket.getInputStream().read(buffer, offset, count)
    override fun write(bytes: ByteArray) = socket.getOutputStream().write(bytes)
    override fun shutdownOutput() = socket.shutdownOutput()
    override fun close() = socket.close()
}
