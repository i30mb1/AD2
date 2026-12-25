@file:OptIn(ExperimentalForeignApi::class)

package n7.ad2.sockets

import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import okio.IOException
import platform.posix.AF_INET
import platform.posix.AF_INET6
import platform.posix.AI_PASSIVE
import platform.posix.ECONNABORTED
import platform.posix.EINPROGRESS
import platform.posix.EINTR
import platform.posix.F_GETFL
import platform.posix.F_SETFL
import platform.posix.IPPROTO_IPV6
import platform.posix.IPPROTO_TCP
import platform.posix.IPV6_V6ONLY
import platform.posix.NI_MAXHOST
import platform.posix.NI_NUMERICHOST
import platform.posix.O_NONBLOCK
import platform.posix.POLLIN
import platform.posix.POLLOUT
import platform.posix.SHUT_RDWR
import platform.posix.SHUT_WR
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_ERROR
import platform.posix.SO_KEEPALIVE
import platform.posix.SO_NOSIGPIPE
import platform.posix.SO_RCVTIMEO
import platform.posix.SO_REUSEADDR
import platform.posix.TCP_KEEPALIVE
import platform.posix.TCP_KEEPCNT
import platform.posix.TCP_KEEPINTVL
import platform.posix.TCP_NODELAY
import platform.posix.TCP_RXT_CONNDROPTIME
import platform.posix.accept
import platform.posix.addrinfo
import platform.posix.bind
import platform.posix.connect
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.freeaddrinfo
import platform.posix.gai_strerror
import platform.posix.getaddrinfo
import platform.posix.getnameinfo
import platform.posix.getsockname
import platform.posix.getsockopt
import platform.posix.listen
import platform.posix.memset
import platform.posix.pipe
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.shutdown
import platform.posix.sockaddr
import platform.posix.sockaddr_in
import platform.posix.sockaddr_in6
import platform.posix.sockaddr_storage
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.strerror
import platform.posix.timeval

private const val WAITING_CLIENTS = 50

// seconds: a phone without a word for 55 is gone
private const val SILENCE = 15
private const val QUESTION_EVERY = 10
private const val QUESTIONS = 4

actual fun listenOn(port: Int, address: String?): Listener = found(address ?: "0.0.0.0", port, AI_PASSIVE) { place ->
    opened(place.ai_family) { descriptor ->
        turn(descriptor, SOL_SOCKET, SO_REUSEADDR, 1)
        // "::" hears the clients of IPv4 too
        if (place.ai_family == AF_INET6) turn(descriptor, IPPROTO_IPV6, IPV6_V6ONLY, 0)
        check(bind(descriptor, place.ai_addr, place.ai_addrlen))
        check(listen(descriptor, WAITING_CLIENTS))
        PosixListener(descriptor)
    }
}

actual fun connectTo(host: String, port: Int, timeout: Duration): Connection = found(host, port) { place ->
    opened(place.ai_family) { descriptor ->
        turn(descriptor, SOL_SOCKET, SO_NOSIGPIPE, 1)
        // connect() itself waits for more than a minute
        val flags = check(fcntl(descriptor, F_GETFL))
        check(fcntl(descriptor, F_SETFL, flags or O_NONBLOCK))
        if (connect(descriptor, place.ai_addr, place.ai_addrlen) < 0) {
            if (errno != EINPROGRESS) throw failure()
            waitForAnswer(descriptor, timeout)
        }
        check(fcntl(descriptor, F_SETFL, flags))
        PosixConnection(descriptor)
    }
}

/** Looks up [host], an address or a name, and gives the first place it is at, of IPv4 if there is one. */
private fun <T> found(host: String, port: Int, flags: Int = 0, block: (addrinfo) -> T): T = memScoped {
    if (port !in 0..0xFFFF) throw IOException("no port $port")
    val hints = alloc<addrinfo>()
    memset(hints.ptr, 0, sizeOf<addrinfo>().convert())
    hints.ai_socktype = SOCK_STREAM
    hints.ai_flags = flags
    val first = alloc<CPointerVar<addrinfo>>()
    val error = getaddrinfo(host, port.toString(), hints.ptr, first.ptr)
    if (error != 0) throw IOException("$host: ${gai_strerror(error)?.toKString()}")
    try {
        val places = generateSequence(first.value?.pointed) { it.ai_next?.pointed }.toList()
        block(places.firstOrNull { it.ai_family == AF_INET } ?: places.firstOrNull() ?: throw IOException("$host is nowhere"))
    } finally {
        freeaddrinfo(first.value)
    }
}

private fun <T> opened(family: Int, block: (Int) -> T): T {
    val descriptor = check(socket(family, SOCK_STREAM, 0))
    try {
        return block(descriptor)
    } catch (e: IOException) {
        platform.posix.close(descriptor)
        throw e
    }
}

private fun waitForAnswer(descriptor: Int, timeout: Duration) = memScoped {
    val end = TimeSource.Monotonic.markNow() + timeout
    val waited = alloc<pollfd>()
    waited.fd = descriptor
    waited.events = POLLOUT.convert()
    while (true) {
        val left = -end.elapsedNow().inWholeMilliseconds
        val answered = if (left > 0) poll(waited.ptr, 1u, left.toInt()) else 0
        if (answered > 0) break
        if (answered == 0) throw IOException("no answer")
        if (errno != EINTR) throw failure()
    }
    val error = alloc<IntVar>()
    val size = alloc<socklen_tVar>()
    size.value = sizeOf<IntVar>().convert()
    check(getsockopt(descriptor, SOL_SOCKET, SO_ERROR, error.ptr, size.ptr))
    if (error.value != 0) throw IOException(strerror(error.value)?.toKString() ?: "error ${error.value}")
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
            var client: Int
            do {
                waitFor(listener, end)
                client = accept(listener, null, null)
                // a client that has left before it was let in is not the end of the port
            } while (client < 0 && (errno == ECONNABORTED || errno == EINTR))
            turn(check(client), SOL_SOCKET, SO_NOSIGPIPE, 1)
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

    override fun sendAtOnce() = descriptor.use { turn(it, IPPROTO_TCP, TCP_NODELAY, 1) }

    override fun watch() = descriptor.use { number ->
        turn(number, SOL_SOCKET, SO_KEEPALIVE, 1)
        turn(number, IPPROTO_TCP, TCP_KEEPALIVE, SILENCE)
        turn(number, IPPROTO_TCP, TCP_KEEPINTVL, QUESTION_EVERY)
        turn(number, IPPROTO_TCP, TCP_KEEPCNT, QUESTIONS)
        // the same for what was sent and is not answered
        turn(number, IPPROTO_TCP, TCP_RXT_CONNDROPTIME, SILENCE + QUESTION_EVERY * QUESTIONS)
    }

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
    val address = alloc<sockaddr_storage>()
    val size = alloc<socklen_tVar>()
    size.value = sizeOf<sockaddr_storage>().convert()
    check(getsockname(descriptor, address.ptr.reinterpret(), size.ptr))
    // the port stands in the same place in the addresses of IPv6
    addressText(address.ptr.reinterpret()).orEmpty() to swapBytes(address.reinterpret<sockaddr_in>().sin_port.toInt())
}

/** @return "192.168.1.15" or "fe80::1%en0", null when it is an address of neither IPv4 nor IPv6 */
fun addressText(address: CPointer<sockaddr>): String? = when (address.pointed.sa_family.toInt()) {
    AF_INET -> ipv4Text(address.reinterpret<sockaddr_in>().pointed.sin_addr.s_addr)
    AF_INET6 -> memScoped {
        val text = allocArray<ByteVar>(NI_MAXHOST)
        val error = getnameinfo(address, sizeOf<sockaddr_in6>().convert(), text, NI_MAXHOST.convert(), null, 0u, NI_NUMERICHOST)
        if (error == 0) text.toKString().removePrefix("::ffff:") else null
    }
    else -> null
}

private fun turn(descriptor: Int, level: Int, option: Int, value: Int) {
    memScoped {
        val number = alloc<IntVar>()
        number.value = value
        setsockopt(descriptor, level, option, number.ptr, sizeOf<IntVar>().convert())
    }
}

/** The network has the high byte of a port first. */
private fun swapBytes(port: Int): Int = (port and 0xFF shl 8) or (port shr 8 and 0xFF)

private fun check(result: Int): Int = if (result < 0) throw failure() else result

private fun failure() = IOException(strerror(errno)?.toKString() ?: "error $errno")
