import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.net.ServerSocket
import java.net.Socket
import OldVersion.Side
import OldVersion.Step
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.debug.junit4.CoroutinesTimeout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import n7.ad2.games.room.CloseReason
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.games.room.RoomMessage
import n7.ad2.games.room.RoomState
import n7.ad2.games.room.WebsocketRoomFactory
import n7.ad2.games.room.internal.HostRoom
import n7.ad2.games.room.internal.WebsocketHostTransport
import n7.ad2.games.room.internal.websocket.Frame
import n7.ad2.games.room.internal.websocket.WebSocketFrames
import n7.ad2.games.room.internal.websocket.WebSocketHandshake
import n7.ad2.games.room.internal.websocket.WebsocketHub
import n7.ad2.sockets.ConnectionReader
import okio.ByteString.Companion.toByteString
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Friends do not update at once: this code has to play with the version 1.0.25 on the other phone. */
internal class OldVersionTest {

    @get:Rule val timeout = CoroutinesTimeout.seconds(15)

    private val scope = CoroutineScope(Job() + Dispatchers.IO)
    private val pixel = Player("host-id", "Pixel 8")
    private val anna = Player("guest-id", "Телефон Анны")

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `a frame has the same bytes`() {
        OldVersion.frames.forEach { old ->
            val mask = if (old.isMasked) old.header.takeLast(4).toByteArray() else null
            val frame = WebSocketFrames.text("a".repeat(old.length), mask)

            assertWithMessage("${old.length} masked=${old.isMasked}").that(frame.copyOf(old.header.size)).isEqualTo(old.header)
            assertWithMessage("${old.length} masked=${old.isMasked}").that(frame.toByteString().sha1().hex()).isEqualTo(old.sha1)
            assertThat(WebSocketFrames.read(ConnectionReader(BytesConnection(frame)))).isEqualTo(Frame.Text("a".repeat(old.length)))
        }
    }

    @Test
    fun `the answer to a handshake has the same bytes`() {
        val request = "GET / HTTP/1.1\r\nHost: 192.168.1.5:4000\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\n\r\n"
        val connection = BytesConnection(request.toByteArray())

        WebSocketHandshake.accept(connection, ConnectionReader(connection))

        assertThat(connection.written.decodeToString()).isEqualTo(OldVersion.ACCEPT)
    }

    @Test
    fun `an old guest plays in the room of a new host and hears the same bytes as from an old one`() = runBlocking {
        val hub = WebsocketHub(scope)
        val transport = WebsocketHostTransport(hub, scope)
        val host = HostRoom(pixel, transport, scope, seedSource = { -5883507221448125226L })
        transport.start("127.0.0.1")
        val port = (host.state.first { it is RoomState.Waiting } as RoomState.Waiting).port
        val sync = async(start = CoroutineStart.UNDISPATCHED) { host.syncEvents.first() }
        val event = async(start = CoroutineStart.UNDISPATCHED) { host.events.first() }

        Socket("127.0.0.1", port).use { guest ->
            guest.says(Step.HANDSHAKE, Side.GUEST)
            guest.says(Step.HELLO, Side.GUEST)
            guest.hears(Step.HANDSHAKE, Side.HOST)
            guest.hears(Step.HELLO, Side.HOST)
            assertThat(host.state.first { it is RoomState.Ready }).isEqualTo(RoomState.Ready(listOf(pixel, anna)))

            guest.says(Step.SYNC, Side.GUEST)
            host.sendSync("lobby", "l;show;VERSUS;")
            guest.hears(Step.SYNC, Side.HOST)
            assertThat(sync.await()).isEqualTo(RoomMessage.Sync("lobby", "r;1", anna.id))

            host.startGame("show", GameMode.VERSUS)
            guest.hears(Step.START, Side.HOST)

            guest.says(Step.EVENT, Side.GUEST)
            host.sendEvent("{\"a\":\"" + "б".repeat(100) + "\"}")
            guest.hears(Step.EVENT, Side.HOST)
            assertThat(event.await()).isEqualTo(RoomMessage.GameEvent(anna.id, "очки " + "7".repeat(300)))

            host.endGame()
            guest.says(Step.LEAVE, Side.GUEST)
            assertThat(host.state.first { it is RoomState.Waiting }).isEqualTo(RoomState.Waiting(pixel, port))
        }
    }

    @Test
    fun `a new guest plays in the room of an old host and says the same as an old one`() = runBlocking {
        ServerSocket(0).use { server ->
            val guest = WebsocketRoomFactory(scope, Dispatchers.IO).join(anna, "127.0.0.1", server.localPort)
            withContext(Dispatchers.IO) { server.accept() }.use { host ->
                host.hearsTheSame(Step.HANDSHAKE)
                host.says(Step.HANDSHAKE, Side.HOST)
                host.hearsTheSame(Step.HELLO)
                host.says(Step.HELLO, Side.HOST)
                assertThat(guest.state.first { it is RoomState.Ready }).isEqualTo(RoomState.Ready(listOf(pixel, anna)))

                val sync = async(start = CoroutineStart.UNDISPATCHED) { guest.syncEvents.first() }
                val event = async(start = CoroutineStart.UNDISPATCHED) { guest.events.first() }
                host.says(Step.SYNC, Side.HOST)
                guest.sendSync("lobby", "r;1")
                host.hearsTheSame(Step.SYNC)
                assertThat(sync.await()).isEqualTo(RoomMessage.Sync("lobby", "l;show;VERSUS;", pixel.id))

                host.says(Step.START, Side.HOST)
                assertThat(guest.state.first { it is RoomState.Playing }).isEqualTo(RoomState.Playing(listOf(pixel, anna), "show", GameMode.VERSUS, -5883507221448125226L))

                host.says(Step.EVENT, Side.HOST)
                guest.sendEvent("очки " + "7".repeat(300))
                host.hearsTheSame(Step.EVENT)
                assertThat(event.await()).isEqualTo(RoomMessage.GameEvent(pixel.id, "{\"a\":\"" + "б".repeat(100) + "\"}"))

                guest.leave()
                host.hearsTheSame(Step.LEAVE)
                assertThat(guest.state.value).isEqualTo(RoomState.Closed(CloseReason.LEFT))
                assertThat(host.getInputStream().read()).isEqualTo(-1)
            }
        }
    }

    /** By small pieces: the network does not keep the borders of what was sent */
    private fun Socket.says(step: Step, side: Side) {
        var rest = OldVersion.said(step, side).toList()
        while (rest.isNotEmpty()) {
            val part = rest.take(Random.nextInt(1, 200))
            getOutputStream().write(part.toByteArray())
            rest = rest.drop(part.size)
        }
    }

    private suspend fun Socket.hears(step: Step, side: Side) {
        val said = OldVersion.said(step, side)
        val heard = withContext(Dispatchers.IO) { getInputStream().readNBytes(said.size) }
        assertWithMessage("step $step").that(heard.decodeToString()).isEqualTo(said.decodeToString())
        assertThat(heard).isEqualTo(said)
    }

    /** The key of the handshake, the port and the masks are different each time, all the rest is not */
    private suspend fun Socket.hearsTheSame(step: Step) {
        val said = OldVersion.said(step, Side.GUEST)
        // the port in the first request may be shorter or longer than the recorded one
        val length = said.size + if (step == Step.HANDSHAKE) localPort.toString().length - Regex("Host: .*:(\\d+)").find(said.decodeToString())!!.groupValues[1].length else 0
        val heard = withContext(Dispatchers.IO) { getInputStream().readNBytes(length) }
        assertWithMessage("step $step").that(plain(heard, step)).isEqualTo(plain(said, step))
    }

    private fun plain(bytes: ByteArray, step: Step): String {
        val input = ConnectionReader(BytesConnection(bytes))
        if (step != Step.HANDSHAKE) return "${WebSocketFrames.read(input)}"
        return bytes.decodeToString().replace(Regex("Host: 127.0.0.1:\\d+"), "Host").replace(Regex("Sec-WebSocket-Key: \\S{22}=="), "Key")
    }
}
