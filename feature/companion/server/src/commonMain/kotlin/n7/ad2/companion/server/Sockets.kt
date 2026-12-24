package n7.ad2.companion.server

import kotlin.time.Duration

/** Takes the connections of a port. Everything here blocks the thread and throws IOException, also when it is closed from another thread. */
internal interface Listener {
    val port: Int
    fun accept(): Connection
    fun close()
}

internal interface Connection {

    /** The address of the phone the client came to. */
    val localHost: String
    val localPort: Int

    /** The answers are small, the system must not wait for more to send with them. */
    fun sendAtOnce()

    /** How long [read] waits. */
    fun setReadTimeout(timeout: Duration)

    /** @return how many bytes came, -1 when the client has said everything */
    fun read(buffer: ByteArray, offset: Int, count: Int): Int
    fun write(bytes: ByteArray)

    /** Nothing more is written, the client still may write. */
    fun shutdownOutput()
    fun close()
}

/** @throws okio.IOException the port is taken */
internal expect fun listenOn(port: Int): Listener
