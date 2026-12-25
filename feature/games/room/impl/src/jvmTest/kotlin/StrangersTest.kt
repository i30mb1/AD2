import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.debug.junit4.CoroutinesTimeout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import n7.ad2.games.room.CloseReason
import n7.ad2.games.room.Player
import n7.ad2.games.room.Room
import n7.ad2.games.room.RoomState
import n7.ad2.games.room.WebsocketRoomFactory
import n7.ad2.games.room.internal.GuestRoom
import n7.ad2.games.room.internal.HostRoom
import n7.ad2.games.room.internal.WebsocketGuestTransport
import n7.ad2.games.room.internal.WebsocketHostTransport
import n7.ad2.games.room.internal.websocket.WebSocketFrames
import n7.ad2.games.room.internal.websocket.WebsocketClient
import n7.ad2.games.room.internal.websocket.WebsocketHub
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The port of the host is open to everyone in the Wi-Fi: whatever they say, the friends can come in and play. */
internal class StrangersTest {

    @get:Rule val timeout = CoroutinesTimeout.seconds(20)

    private val scope = CoroutineScope(Job() + Dispatchers.IO)
    private val factory = WebsocketRoomFactory(scope, Dispatchers.IO)
    private val friend = Player("friend", "Friend")
    private val strangers = mutableListOf<Socket>()

    @After
    fun tearDown() {
        strangers.forEach(Socket::close)
        scope.cancel()
    }

    private suspend fun host(patience: Int? = null): Pair<Room, Int> {
        val me = Player("host", "Host")
        val room = if (patience == null) {
            factory.host(me, LOOPBACK)
        } else {
            val transport = WebsocketHostTransport(WebsocketHub(scope, patience.milliseconds), scope)
            HostRoom(me, transport, scope).also { transport.start(LOOPBACK) }
        }
        return room to (room.state.first { it is RoomState.Waiting } as RoomState.Waiting).port
    }

    private fun stranger(port: Int) = Socket(LOOPBACK, port).also { strangers += it }

    /** Knows how to come in */
    private fun rude(port: Int) = stranger(port).apply {
        getOutputStream().write("GET / HTTP/1.1\r\nSec-WebSocket-Key: abc\r\n\r\n".toByteArray())
        while (getInputStream().read() != '='.code) Unit
        repeat(4) { getInputStream().read() }
    }

    private suspend fun Socket.isShownTheDoor(): Boolean = withContext(Dispatchers.IO) {
        soTimeout = 5_000
        try {
            getInputStream().read() == -1
        } catch (_: java.net.SocketTimeoutException) {
            false
        } catch (_: IOException) {
            true
        }
    }

    private suspend fun friendComesIn(port: Int) {
        val room = factory.join(friend, LOOPBACK, port)
        assertThat(room.state.first { it is RoomState.Ready || it is RoomState.Closed }).isInstanceOf(RoomState.Ready::class.java)
        room.leave()
    }

    @Test
    fun `a frame that promises too much is not waited for`() = runBlocking {
        val (_, port) = host()
        for (length in listOf(Long.MAX_VALUE, -1L, Int.MAX_VALUE.toLong(), 1L shl 32, 100_000_000L)) {
            val rude = rude(port)
            rude.getOutputStream().write(byteArrayOf(0x81.toByte(), 0xFF.toByte()) + java.nio.ByteBuffer.allocate(8).putLong(length).array() + ByteArray(4) + ByteArray(100))

            assertWithMessage("$length").that(rude.isShownTheDoor()).isTrue()
        }
        friendComesIn(port)
    }

    @Test
    fun `a text in several frames is not taken`() = runBlocking {
        val (host, port) = host()
        val hello = """{"type":"hello","player":{"id":"x","name":"X"},"protocolVersion":3}"""
        val rude = rude(port)
        rude.getOutputStream().write(WebSocketFrames.text(hello, WebSocketFrames.newMask()).also { it[0] = 0x01 })

        assertThat(rude.isShownTheDoor()).isTrue()
        assertThat(host.state.value).isInstanceOf(RoomState.Waiting::class.java)
        friendComesIn(port)
    }

    @Test
    fun `a request without an end is not read for ever`() = runBlocking {
        val (_, port) = host()
        val line = stranger(port)
        val lines = stranger(port)
        try {
            line.getOutputStream().write(ByteArray(2_000_000) { 'a'.code.toByte() })
        } catch (_: IOException) {
            // the door is shown before the end
        }
        try {
            lines.getOutputStream().write("a: b\r\n".repeat(200_000).toByteArray())
        } catch (_: IOException) {
            // the same
        }

        assertThat(line.isShownTheDoor()).isTrue()
        assertThat(lines.isShownTheDoor()).isTrue()
        friendComesIn(port)
    }

    @Test
    fun `a crowd that is silent does not take all the places`() = runBlocking {
        val (_, port) = host(patience = 500)

        repeat(100) { stranger(port) }

        assertThat(strangers.first().isShownTheDoor()).isTrue()
        assertThat(strangers.last().isShownTheDoor()).isTrue()
        friendComesIn(port)
    }

    @Test
    fun `a friend who has said the first word may be silent`() = runBlocking {
        val (host, port) = host(patience = 200)
        val room = factory.join(friend, LOOPBACK, port)
        room.state.first { it is RoomState.Ready }

        Thread.sleep(800)

        assertThat(host.state.value).isInstanceOf(RoomState.Ready::class.java)
        assertThat(room.state.value).isInstanceOf(RoomState.Ready::class.java)
    }

    @Test
    fun `noise does not break the room`() = runBlocking {
        val (host, port) = host()
        val random = Random(7)
        val texts = listOf("", "{", "null", "[]", "{\"type\":\"hello\"}", "{\"type\":\"roster\",\"players\":[]}", "{\"type\":\"leave\",\"playerId\":\"host\"}", "{\"type\":\"sync\",\"channel\":1}")
        repeat(60) { number ->
            val rude = if (number % 3 == 0) stranger(port) else rude(port)
            try {
                rude.getOutputStream().write(if (number % 3 == 2) WebSocketFrames.text(texts[number / 3 % texts.size], WebSocketFrames.newMask()) else random.nextBytes(random.nextInt(1, 3_000)))
                rude.close()
            } catch (_: IOException) {
                // the door is shown before the end
            }
        }

        assertThat(host.state.value).isInstanceOf(RoomState.Waiting::class.java)
        friendComesIn(port)
    }

    @Test
    fun `a host that lets in and is silent is not waited for ever`() = runBlocking {
        ServerSocket(0).use { server ->
            val transport = WebsocketGuestTransport(WebsocketClient(scope, patience = 300.milliseconds), scope)
            val room = GuestRoom(friend, transport, scope)
            transport.connect(LOOPBACK, server.localPort)

            assertThat(room.state.first { it is RoomState.Closed }).isEqualTo(RoomState.Closed(CloseReason.CONNECTION_FAILED))
        }
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
    }
}
