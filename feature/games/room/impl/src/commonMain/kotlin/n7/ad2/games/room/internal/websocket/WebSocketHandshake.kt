package n7.ad2.games.room.internal.websocket

import kotlin.random.Random
import n7.ad2.sockets.Connection
import n7.ad2.sockets.ConnectionReader
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString

/** Рукопожатие websocket (RFC-6455#section-1.3) с обеих сторон */
internal object WebSocketHandshake {

    private const val GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    private const val LINE_LIMIT = 8 * 1024
    private const val LINES_LIMIT = 100

    /** Клиент: просит перейти на websocket. [input] отдаст фреймы, идущие следом за ответом */
    fun request(connection: Connection, input: ConnectionReader, host: String, port: Int) {
        val key = Random.nextBytes(16).toByteString().base64()
        connection.write("GET / HTTP/1.1\r\nHost: $host:$port\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\n\r\n".encodeToByteArray())
        val status = readHeaderLines(input).firstOrNull().orEmpty()
        check(" 101 " in status) { "Not a websocket server: $status" }
    }

    /**
     * Читает HTTP-запрос клиента и отвечает 101 Switching Protocols.
     * Чтобы доказать рукопожатие: значение [Sec-WebSocket-Key] склеивается с GUID, хэшируется SHA-1 и уходит в Base64
     * заголовком [Sec-WebSocket-Accept]. Без ключа (не websocket-клиент) - [IllegalStateException].
     */
    fun accept(connection: Connection, input: ConnectionReader) {
        val key = readHeaders(input)["Sec-WebSocket-Key"] ?: error("Not a websocket request")
        val accept = (key + GUID).encodeUtf8().sha1().base64()
        connection.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\n\r\n".encodeToByteArray())
    }

    /**
     * Заголовки "name: value" до пустой строки; split(":", limit = 2) оставляет двоеточия внутри значения (RFC-822#section-3.2)
     */
    private fun readHeaders(input: ConnectionReader): Map<String, String> = readHeaderLines(input)
        .mapNotNull { line ->
            val parts = line.split(":", limit = 2)
            if (parts.size < 2) null else parts[0].trim() to parts[1].trim()
        }
        .toMap()

    fun readHeaderLines(input: ConnectionReader): List<String> {
        val lines = mutableListOf<String>()
        while (lines.size < LINES_LIMIT) {
            val line = input.readLine(LINE_LIMIT) { error("Too long a header") } ?: error("Stream closed before end of HTTP headers")
            if (line.isEmpty()) return lines
            lines += line
        }
        error("Too many headers")
    }
}
