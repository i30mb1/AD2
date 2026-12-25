package n7.ad2.sockets

import kotlin.time.Duration

/** Takes the connections of a port. Everything here blocks the thread and throws IOException, also when it is closed from another thread. */
interface Listener {
    val port: Int
    fun accept(): Connection
    fun close()
}

interface Connection {

    /** The address of the phone the client came to. */
    val localHost: String
    val localPort: Int

    /** The answers are small, the system must not wait for more to send with them. */
    fun sendAtOnce()

    /** The other side may be gone without a word: the system asks it now and then, and [read] fails when it is silent. */
    fun watch()

    /** How long [read] waits, zero - as long as it takes. */
    fun setReadTimeout(timeout: Duration)

    /** @return how many bytes came, -1 when the client has said everything */
    fun read(buffer: ByteArray, offset: Int, count: Int): Int
    fun write(bytes: ByteArray)

    /** Nothing more is written, the client still may write. */
    fun shutdownOutput()
    fun close()
}

/**
 * @param port 0 - any free one
 * @param address of the phone to be heard on: null - every one it has, "::" - every one, of IPv6 for sure
 * @throws okio.IOException the port is taken
 */
expect fun listenOn(port: Int, address: String? = null): Listener

/**
 * @param host an address or a name
 * @throws okio.IOException nobody answered
 */
expect fun connectTo(host: String, port: Int, timeout: Duration): Connection
