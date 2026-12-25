import com.google.common.truth.Truth
import n7.ad2.games.room.internal.websocket.Frame
import n7.ad2.games.room.internal.websocket.WebSocketFrames
import n7.ad2.games.room.internal.websocket.WebSocketHandshake
import n7.ad2.sockets.ConnectionReader
import org.junit.Test

internal class WebSocketFramesTest {

    private fun input(bytes: ByteArray, atOnce: Int = Int.MAX_VALUE) = ConnectionReader(BytesConnection(bytes, atOnce))

    private fun frame(text: String, mask: Boolean) = WebSocketFrames.text(text, if (mask) WebSocketFrames.newMask() else null)

    private fun roundTrip(text: String, mask: Boolean): Frame = WebSocketFrames.read(input(frame(text, mask)))

    @Test
    fun `text of any length survives masked and unmasked`() {
        for (length in listOf(0, 1, 125, 126, 300, 65535, 70000)) {
            for (mask in listOf(true, false)) {
                val text = "a".repeat(length)
                Truth.assertWithMessage("length=$length mask=$mask").that(roundTrip(text, mask)).isEqualTo(Frame.Text(text))
            }
        }
    }

    @Test
    fun `cyrillic text survives`() {
        val text = "привет".repeat(30)

        Truth.assertThat(roundTrip(text, mask = true)).isEqualTo(Frame.Text(text))
    }

    @Test
    fun `length 126 frame header is 0x7E followed by two bytes`() {
        val bytes = frame("a".repeat(126), mask = false)

        Truth.assertThat(bytes[1].toInt()).isEqualTo(126)
        Truth.assertThat(bytes[2].toInt()).isEqualTo(0x00)
        Truth.assertThat(bytes[3].toInt()).isEqualTo(0x7E)
    }

    @Test
    fun `payload arriving in small chunks is read completely`() {
        val text = "b".repeat(5000)

        Truth.assertThat(WebSocketFrames.read(input(frame(text, mask = true), atOnce = 7))).isEqualTo(Frame.Text(text))
    }

    @Test
    fun `empty stream reads as Close`() {
        Truth.assertThat(WebSocketFrames.read(input(ByteArray(0)))).isEqualTo(Frame.Close)
    }

    @Test
    fun `http headers are read without consuming the frame that follows`() {
        val input = input("GET / HTTP/1.1\r\nUpgrade: websocket\r\nSec-WebSocket-Key: abc\r\n\r\n".toByteArray() + frame("hello", mask = true))

        val lines = WebSocketHandshake.readHeaderLines(input)

        Truth.assertThat(lines).containsExactly("GET / HTTP/1.1", "Upgrade: websocket", "Sec-WebSocket-Key: abc").inOrder()
        Truth.assertThat(WebSocketFrames.read(input)).isEqualTo(Frame.Text("hello"))
    }
}
