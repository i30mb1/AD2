package n7.ad2.games.room.internal.websocket

import kotlin.experimental.xor
import kotlin.random.Random
import n7.ad2.sockets.ConnectionReader
import okio.Buffer

internal sealed interface Frame {
    data class Text(val text: String) : Frame
    data object Close : Frame
}

/**
 * Текстовые фреймы RFC-6455#section-5.2: длина до 125 байт - в 7 битах, до 65535 - 126 + 2 байта, больше - 127 + 8 байт
 */
internal object WebSocketFrames {

    private const val FIN_TEXT = 0b10000001
    private const val MASK_BIT = 0b10000000
    private const val LENGTH_16 = 126
    private const val LENGTH_64 = 127

    // комната говорит короче: больше может пообещать только чужой
    private const val PAYLOAD_LIMIT = 4L * 1024 * 1024

    fun newMask(): ByteArray = Random.nextBytes(4)

    /**
     * @param mask клиент обязан маскировать фреймы, сервер - нет (RFC-6455#section-5.3)
     */
    fun text(text: String, mask: ByteArray?): ByteArray {
        val payload = text.encodeToByteArray()
        val maskBit = if (mask != null) MASK_BIT else 0
        val frame = Buffer()
        frame.writeByte(FIN_TEXT)
        when {
            payload.size < LENGTH_16 -> frame.writeByte(maskBit or payload.size)
            payload.size <= 0xFFFF -> frame.writeByte(maskBit or LENGTH_16).writeShort(payload.size)
            else -> frame.writeByte(maskBit or LENGTH_64).writeLong(payload.size.toLong())
        }
        if (mask != null) frame.write(mask).write(payload.masked(mask)) else frame.write(payload)
        return frame.readByteArray()
    }

    /** Текст из нескольких фреймов, ping и двоичное комната не шлет: все, кроме целого текста, - [Frame.Close] */
    fun read(input: ConnectionReader): Frame {
        if (input.read() != FIN_TEXT) return Frame.Close
        val second = input.read()
        if (second == -1) return Frame.Close
        val length = when (val short = second and MASK_BIT.inv()) {
            LENGTH_16 -> (Buffer().write(input.readFully(2)).readShort().toInt() and 0xFFFF).toLong()
            LENGTH_64 -> Buffer().write(input.readFully(8)).readLong()
            else -> short.toLong()
        }
        if (length !in 0..PAYLOAD_LIMIT) return Frame.Close
        val mask = if (second and MASK_BIT != 0) input.readFully(4) else null
        val payload = input.readFully(length.toInt())
        return Frame.Text((if (mask != null) payload.masked(mask) else payload).decodeToString())
    }

    private fun ByteArray.masked(mask: ByteArray) = ByteArray(size) { index -> this[index] xor mask[index % 4] }
}
