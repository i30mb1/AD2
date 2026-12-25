import kotlin.time.Duration
import n7.ad2.sockets.Connection

/** Says [bytes], not more than [atOnce] of them at a time, and remembers what it was told */
internal class BytesConnection(private val bytes: ByteArray, private val atOnce: Int = Int.MAX_VALUE) : Connection {
    private var next = 0
    var written = ByteArray(0)
        private set

    override val localHost = "127.0.0.1"
    override val localPort = 0

    override fun read(buffer: ByteArray, offset: Int, count: Int): Int {
        if (next == bytes.size) return -1
        val part = minOf(count, atOnce, bytes.size - next)
        bytes.copyInto(buffer, offset, next, next + part)
        next += part
        return part
    }

    override fun write(bytes: ByteArray) {
        written += bytes
    }

    override fun sendAtOnce() = Unit
    override fun watch() = Unit
    override fun setReadTimeout(timeout: Duration) = Unit
    override fun shutdownOutput() = Unit
    override fun close() = Unit
}
