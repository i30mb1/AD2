package n7.ad2.sockets

import okio.Buffer
import okio.EOFException

private const val BUFFER = 8 * 1024

/** Takes the bytes of [connection] by big pieces and gives them by small ones. */
class ConnectionReader(private val connection: Connection) {

    private val buffer = ByteArray(BUFFER)
    private var next = 0
    private var end = 0

    /** @return -1 at the end */
    fun read(): Int = if (fill()) buffer[next++].toInt() and 0xFF else -1

    /** @return up to [limit] bytes, null at the end */
    fun read(limit: Int): ByteArray? {
        if (!fill()) return null
        val count = minOf(limit, end - next)
        return buffer.copyOfRange(next, next + count).also { next += count }
    }

    /**
     * The memory is taken as the bytes come, not by the promise of the other side.
     * @throws EOFException the other side said less
     */
    fun readFully(count: Int): ByteArray {
        val bytes = Buffer()
        while (bytes.size < count) bytes.write(read(count - bytes.size.toInt()) ?: throw EOFException())
        return bytes.readByteArray()
    }

    /** @return null at the end */
    fun readLine(limit: Int, onTooLong: () -> Nothing): String? {
        val line = Buffer()
        while (true) {
            val byte = read()
            if (byte < 0) return null
            if (byte == '\n'.code) return line.readUtf8().removeSuffix("\r")
            if (line.size == limit.toLong()) onTooLong()
            line.writeByte(byte)
        }
    }

    private fun fill(): Boolean {
        if (next < end) return true
        next = 0
        end = connection.read(buffer, 0, buffer.size).coerceAtLeast(0)
        return end > 0
    }
}
