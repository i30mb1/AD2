package n7.ad2.companion.server

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream

private const val BODY_LIMIT = 4 * 1024 * 1024
private const val LINE_LIMIT = 16 * 1024
private const val HEADERS_LIMIT = 100

private val hostPort = Regex(""":\d*$""")
private val ipv6 = Regex("""\[[0-9a-f:.]+(%[0-9a-z._~-]+)?]""")

/** @property isLast the connection is closed after the answer */
internal class HttpRequest(val method: String, val path: String, val language: String?, val body: ByteArray, val isLast: Boolean)

/** The request can not be read further: the client gets [status] and the connection is closed. */
internal class HttpException(val status: String) : Exception(status)

/**
 * Reads the next request of the connection.
 * @param onContinue the client waits for "100 Continue" before it sends the body
 * @return null when the client has left
 */
internal fun InputStream.readRequest(onContinue: () -> Unit): HttpRequest? {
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

private fun InputStream.readHeaders(): Map<String, List<String>> {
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
private fun InputStream.readBody(length: Int): ByteArray {
    val body = ByteArrayOutputStream()
    val buffer = ByteArray(LINE_LIMIT)
    while (body.size() < length) {
        val read = read(buffer, 0, minOf(buffer.size, length - body.size()))
        if (read < 0) throw EOFException()
        body.write(buffer, 0, read)
    }
    return body.toByteArray()
}

/** @return null at the end of the stream */
private fun InputStream.readLine(): String? {
    val line = ByteArrayOutputStream()
    while (true) {
        val byte = read()
        if (byte < 0) return null
        if (byte == '\n'.code) return line.toString("UTF-8").removeSuffix("\r")
        if (line.size() == LINE_LIMIT) throw HttpException("431 Request Header Fields Too Large")
        line.write(byte)
    }
}

/** A site can point its own name at the phone and read the file with the token through the browser of the player; an address can not be faked so. */
private fun isAddress(host: String): Boolean {
    val name = host.lowercase().replace(hostPort, "")
    return name == "localhost" || ipv4(name) != null || ipv6.matches(name)
}
