package n7.ad2.companion.server

import okio.Buffer
import okio.EOFException

private const val BODY_LIMIT = 4 * 1024 * 1024
private const val LINE_LIMIT = 16 * 1024
private const val HEADERS_LIMIT = 100
private const val BUFFER = 8 * 1024

private val hostPort = Regex(""":\d*$""")
private val ipv6 = Regex("""\[[0-9a-f:.]+(%[0-9a-z._~-]+)?]""")

/** @property isLast the connection is closed after the answer */
internal class HttpRequest(val method: String, val path: String, val language: String?, val body: ByteArray, val isLast: Boolean)

/** The request can not be read further: the client gets [status] and the connection is closed. */
internal class HttpException(val status: String) : Exception(status)

/** Takes the bytes of [connection] by big pieces and gives them by small ones. */
internal class ConnectionReader(private val connection: Connection) {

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

    private fun fill(): Boolean {
        if (next < end) return true
        next = 0
        end = connection.read(buffer, 0, buffer.size).coerceAtLeast(0)
        return end > 0
    }
}

/**
 * Reads the next request of the connection.
 * @param onContinue the client waits for "100 Continue" before it sends the body
 * @return null when the client has left
 */
internal fun ConnectionReader.readRequest(onContinue: () -> Unit): HttpRequest? {
    // some clients put an extra line break after the body
    val start = readLine()?.ifEmpty { readLine() } ?: return null
    val parts = start.split(' ')
    if (parts.size != 3 || !parts[2].startsWith("HTTP/1.")) throw HttpException("400 Bad Request")
    val (method, target, version) = parts
    val headers = readHeaders()

    if (headers["host"].orEmpty().any { !isAddress(it) }) throw HttpException("403 Forbidden")
    if ("transfer-encoding" in headers) throw HttpException("411 Length Required")
    val length = bodyLength(headers["content-length"].orEmpty())
    if (headers["expect"].orEmpty().any { it.equals("100-continue", ignoreCase = true) }) onContinue()

    return HttpRequest(
        method = method,
        path = target.substringBefore('?'),
        language = headers["accept-language"]?.joinToString(),
        body = readBody(length),
        isLast = version == "HTTP/1.0" || headers["connection"].orEmpty().any { it.contains("close", ignoreCase = true) },
    )
}

private fun ConnectionReader.readHeaders(): Map<String, List<String>> {
    val headers = mutableListOf<Pair<String, String>>()
    while (true) {
        val line = readLine() ?: throw EOFException()
        if (line.isEmpty()) return headers.groupBy({ it.first }, { it.second })
        if (headers.size == HEADERS_LIMIT) throw HttpException("431 Request Header Fields Too Large")
        val colon = line.indexOf(':')
        if (colon < 1) throw HttpException("400 Bad Request")
        headers += line.take(colon).lowercase() to line.substring(colon + 1).trim()
    }
}

private fun bodyLength(values: List<String>): Int {
    if (values.isEmpty()) return 0
    val value = values.distinct().singleOrNull()
    if (value.isNullOrEmpty() || value.any { it !in '0'..'9' }) throw HttpException("400 Bad Request")
    return value.toIntOrNull()?.takeIf { it <= BODY_LIMIT } ?: throw HttpException("413 Content Too Large")
}

/** The memory is taken as the bytes come, not by the promise of the client. */
private fun ConnectionReader.readBody(length: Int): ByteArray {
    val body = Buffer()
    while (body.size < length) body.write(read(length - body.size.toInt()) ?: throw EOFException())
    return body.readByteArray()
}

/** @return null at the end of the stream */
private fun ConnectionReader.readLine(): String? {
    val line = Buffer()
    while (true) {
        val byte = read()
        if (byte < 0) return null
        if (byte == '\n'.code) return line.readUtf8().removeSuffix("\r")
        if (line.size == LINE_LIMIT.toLong()) throw HttpException("431 Request Header Fields Too Large")
        line.writeByte(byte)
    }
}

/** A site can point its own name at the phone and read the file with the token through the browser of the player; an address can not be faked so. */
private fun isAddress(host: String): Boolean {
    val name = host.lowercase().replace(hostPort, "")
    return name == "localhost" || ipv4(name) != null || ipv6.matches(name)
}
