@file:OptIn(ExperimentalForeignApi::class)

package n7.ad2.companion.server

import kotlin.time.Duration
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import okio.IOException
import platform.posix.AF_INET
import platform.posix.EINTR
import platform.posix.IPPROTO_TCP
import platform.posix.POLLIN
import platform.posix.SHUT_RDWR
import platform.posix.SHUT_WR
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_NOSIGPIPE
import platform.posix.SO_RCVTIMEO
import platform.posix.SO_REUSEADDR
import platform.posix.TCP_NODELAY
import platform.posix.accept
import platform.posix.bind
import platform.posix.errno
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.pipe
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.shutdown
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.strerror
import platform.posix.timeval

private const val WAITING_CLIENTS = 50

internal actual fun listenOn(port: Int): Listener {
    val descriptor = check(socket(AF_INET, SOCK_STREAM, 0))
    try {
        turnOn(descriptor, SOL_SOCKET, SO_REUSEADDR)
        memScoped {
            // all zeros: any address of the phone
            val address = alloc<sockaddr_in>()
            address.sin_len = sizeOf<sockaddr_in>().convert()
            address.sin_family = AF_INET.convert()
            address.sin_port = swapBytes(port).convert()
            address.sin_addr.s_addr = 0u
            check(bind(descriptor, address.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()))
        }
        check(listen(descriptor, WAITING_CLIENTS))
        return PosixListener(descriptor)
    } catch (e: IOException) {
        platform.posix.close(descriptor)
        throw e
    }
}

/**
 * A descriptor that several threads use. The system gives the number of a closed one to the next file,
 * so it is closed by the last who uses it.
 */
private class Descriptor(private val number: Int, private val wakeUp: (Int) -> Unit = {}) {

    private val lock = SynchronizedObject()
    private var users = 0
    private var isClosed = false

    fun <T> use(block: (Int) -> T): T {
        synchronized(lock) {
            if (isClosed) throw IOException("closed")
            users++
        }
        try {
            return block(number)
        } finally {
            synchronized(lock) {
                users--
                if (isClosed && users == 0) platform.posix.close(number)
            }
        }
    }

    fun close() {
        synchronized(lock) {
            if (isClosed) return
            isClosed = true
            if (users == 0) platform.posix.close(number) else wakeUp(number)
        }
    }
}

private class PosixListener(descriptor: Int) : Listener {

    private val descriptor = Descriptor(descriptor)

    // closing the port does not wake a thread that waits for a client, so it waits for the end of this pipe too
    private val pipeOut: Descriptor
    private val pipeIn: Descriptor

    init {
        memScoped {
            val ends = allocArray<IntVar>(2)
            check(pipe(ends))
            pipeOut = Descriptor(ends[0])
            pipeIn = Descriptor(ends[1])
        }
    }

    override val port: Int = localAddress(descriptor).second

    override fun accept(): Connection = descriptor.use { listener ->
        pipeOut.use { end ->
            waitFor(listener, end)
            val client = check(accept(listener, null, null))
            turnOn(client, SOL_SOCKET, SO_NOSIGPIPE)
            PosixConnection(client)
        }
    }

    override fun close() {
        descriptor.close()
        pipeIn.close()
        pipeOut.close()
    }

    private fun waitFor(listener: Int, end: Int) = memScoped {
        val waited = allocArray<pollfd>(2)
        waited[0].fd = listener
        waited[0].events = POLLIN.convert()
        waited[1].fd = end
        waited[1].events = POLLIN.convert()
        while (poll(waited, 2u, -1) < 0) if (errno != EINTR) throw failure()
        if (waited[1].revents.toInt() != 0) throw IOException("closed")
        if (waited[0].revents.toInt() and POLLIN == 0) throw IOException("the system took the port away")
    }
}

private class PosixConnection(descriptor: Int) : Connection {

    private val descriptor = Descriptor(descriptor) { shutdown(it, SHUT_RDWR) }

    // only when it is asked for: a client that has left already has no address, and that must not stop the server
    private val address by lazy { this.descriptor.use(::localAddress) }

    override val localHost: String get() = address.first
    override val localPort: Int get() = address.second

    override fun sendAtOnce() = descriptor.use { turnOn(it, IPPROTO_TCP, TCP_NODELAY) }

    override fun setReadTimeout(timeout: Duration) = descriptor.use { number ->
        memScoped {
            val time = alloc<timeval>()
            time.tv_sec = timeout.inWholeSeconds.convert()
            time.tv_usec = (timeout.inWholeMicroseconds % 1_000_000).convert()
            check(setsockopt(number, SOL_SOCKET, SO_RCVTIMEO, time.ptr, sizeOf<timeval>().convert()))
        }
        Unit
    }

    override fun read(buffer: ByteArray, offset: Int, count: Int): Int = descriptor.use { number ->
        buffer.usePinned { bytes ->
            while (true) {
                val came = recv(number, bytes.addressOf(offset), count.convert(), 0).toInt()
                if (came > 0) return@usePinned came
                if (came == 0) return@usePinned -1
                if (errno != EINTR) throw failure()
            }
            @Suppress("UNREACHABLE_CODE")
            -1
        }
    }

    override fun write(bytes: ByteArray) = descriptor.use { number ->
        bytes.usePinned { pinned ->
            var sent = 0
            while (sent < bytes.size) {
                val gone = send(number, pinned.addressOf(sent), (bytes.size - sent).convert(), 0).toInt()
                if (gone >= 0) sent += gone else if (errno != EINTR) throw failure()
            }
        }
    }

    override fun shutdownOutput() = descriptor.use { number ->
        check(shutdown(number, SHUT_WR))
        Unit
    }

    override fun close() = descriptor.close()
}

private fun localAddress(descriptor: Int): Pair<String, Int> = memScoped {
    val address = alloc<sockaddr_in>()
    val size = alloc<socklen_tVar>()
    size.value = sizeOf<sockaddr_in>().convert()
    check(getsockname(descriptor, address.ptr.reinterpret(), size.ptr))
    ipv4Text(address.sin_addr.s_addr) to swapBytes(address.sin_port.toInt())
}

private fun turnOn(descriptor: Int, level: Int, option: Int) {
    memScoped {
        val on = alloc<IntVar>()
        on.value = 1
        setsockopt(descriptor, level, option, on.ptr, sizeOf<IntVar>().convert())
    }
}

/** The network has the high byte of a port first. */
private fun swapBytes(port: Int): Int = (port and 0xFF shl 8) or (port shr 8 and 0xFF)

private fun check(result: Int): Int = if (result < 0) throw failure() else result

private fun failure() = IOException(strerror(errno)?.toKString() ?: "error $errno")
