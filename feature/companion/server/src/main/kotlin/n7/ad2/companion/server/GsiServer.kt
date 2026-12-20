package n7.ad2.companion.server

import java.io.IOException
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val PORTS_TO_TRY = 6
private const val LAST_PORT = 65_535
private const val CONNECTIONS_LIMIT = 16
private val LISTEN_AGAIN_AFTER = 200.milliseconds

/**
 * The phone side of Game State Integration: takes the packets of Dota and gives the computer the page with the config file.
 * Every connection holds a thread, so the dispatcher must have 20 of them to spare, as Dispatchers.IO does.
 */
class GsiServer internal constructor(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val token: String,
    timeSource: TimeSource,
    private val readTimeout: Duration,
    private val bind: (port: Int) -> ServerSocket,
) {

    /** @param token goes into the config file, packets without it are dropped; only letters and digits */
    constructor(scope: CoroutineScope, dispatcher: CoroutineDispatcher, token: String) :
        this(scope, dispatcher, token, TimeSource.Monotonic, 60.seconds, ::ServerSocket)

    sealed interface Event {
        data object PageOpened : Event

        /** @property address what Dota will send to from now on, "192.168.1.15:3000" */
        data class FileTaken(val address: String) : Event

        data class Packet(val json: String) : Event

        /** Dota writes with the file of another phone or of an earlier install: the new one is not in its folder or the game was not restarted. */
        data object OldFile : Event
    }

    /** From start to stop. Its fields are under [lock]. */
    private class Session {
        var job: Job? = null
        var server: ServerSocket? = null
        val connections = mutableSetOf<Socket>()
    }

    @Serializable
    private class Signed(val auth: Auth) {
        @Serializable
        class Auth(val token: String)
    }

    @Serializable
    private class FromDota(val provider: Provider) {
        @Serializable
        class Provider(val name: String)
    }

    private class Reply(val status: String, val headers: String = "", val body: ByteArray = ByteArray(0))

    private val json = Json { ignoreUnknownKeys = true }
    private val progress = Progress(timeSource)
    private val box = EventBox()
    private val lock = Any()
    private var session: Session? = null
    private val _port = MutableStateFlow<Int?>(null)
    private val _isFailed = MutableStateFlow(false)

    /** For one reader. A slow reader gets only the latest packet. */
    val events: Flow<Event> = box.events

    /** The file has the key in it: it is given only while the player is connecting, not to every neighbour in the network. */
    @Volatile
    var isFileGiven = false

    /** The port the server listens on, null while it does not. */
    val port: StateFlow<Int?> = _port.asStateFlow()

    /** No port was free. [start] may be called again. */
    val isFailed: StateFlow<Boolean> = _isFailed.asStateFlow()

    /** Does nothing when the server works already. */
    fun start(preferredPort: Int = DEFAULT_PORT) {
        synchronized(lock) {
            if (session != null) return
            val session = Session()
            this.session = session
            _isFailed.value = false
            session.job = scope.launch(dispatcher) {
                // the threads hang in accept() and read(), only closed sockets let them go
                val closer = launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        awaitCancellation()
                    } finally {
                        end(session)
                    }
                }
                listen(session, preferredPort)
                end(session, isFailed = true)
                closer.cancel()
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            val session = session ?: return
            end(session)
            session.job?.cancel()
        }
    }

    private fun end(session: Session, isFailed: Boolean = false) {
        synchronized(lock) {
            if (this.session !== session) return
            this.session = null
            _port.value = null
            _isFailed.value = isFailed
            session.server?.close()
            session.connections.forEach(Socket::close)
        }
    }

    /** Returns when there is no port to listen on. The system may take the socket away while the phone sleeps, then it is opened again. */
    private suspend fun CoroutineScope.listen(session: Session, preferredPort: Int) {
        while (true) {
            val server = bindNear(preferredPort) ?: return
            synchronized(lock) {
                if (this@GsiServer.session !== session) {
                    server.close()
                    return
                }
                session.server = server
                _port.value = server.localPort
            }
            try {
                while (true) welcome(server.accept(), session)
            } catch (_: IOException) {
                server.close()
            }
            delay(LISTEN_AGAIN_AFTER)
        }
    }

    private fun bindNear(preferredPort: Int): ServerSocket? = (preferredPort..LAST_PORT).take(PORTS_TO_TRY).firstNotNullOfOrNull { port ->
        try {
            bind(port)
        } catch (_: IOException) {
            null
        }
    }

    private fun CoroutineScope.welcome(socket: Socket, session: Session) {
        val isPlaceFree = synchronized(lock) {
            this@GsiServer.session === session && session.connections.size < CONNECTIONS_LIMIT && session.connections.add(socket)
        }
        launch(dispatcher) {
            try {
                if (isPlaceFree) serve(socket) else socket.getOutputStream().send(Reply("503 Service Unavailable"), isLast = true)
            } catch (_: Exception) {
                // the client went away or is rude, the others go on; nothing here suspends, so it is never a cancellation
            } finally {
                synchronized(lock) { session.connections -= socket }
                socket.close()
            }
        }
    }

    private fun serve(socket: Socket) {
        socket.soTimeout = readTimeout.inWholeMilliseconds.toInt()
        socket.tcpNoDelay = true
        val input = socket.getInputStream().buffered()
        val output = socket.getOutputStream()
        do {
            val request = try {
                input.readRequest(onContinue = { output.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray()) }) ?: return
            } catch (e: HttpException) {
                output.send(Reply(e.status), isLast = true)
                socket.waitForClient()
                return
            }
            output.send(answer(request, socket), request.isLast)
        } while (!request.isLast)
    }

    private fun answer(request: HttpRequest, socket: Socket): Reply = when {
        request.method == "POST" -> packet(request.body)
        request.method != "GET" -> Reply("404 Not Found")
        request.path == "/" -> page(request.language)
        request.path == CONFIG_PATH -> if (isFileGiven) config(socket) else Reply("403 Forbidden")
        request.path == "/status" -> ok("application/json", progress.json().toByteArray())
        else -> ComputerPage.asset(request.path)?.let { ok(it.type, it.bytes) } ?: Reply("404 Not Found")
    }

    private fun packet(body: ByteArray): Reply {
        val text = body.decodeToString()
        if (!isMine(text)) {
            if (isFromDota(text)) {
                progress.onOldFile()
                box.put(Event.OldFile)
            }
            return Reply("401 Unauthorized")
        }
        progress.onPacket()
        box.put(Event.Packet(text))
        return Reply("200 OK")
    }

    private fun page(language: String?): Reply {
        progress.onPageOpened()
        box.put(Event.PageOpened)
        return ok("text/html; charset=utf-8", ComputerPage.html(ComputerPage.language(language)).toByteArray())
    }

    private fun config(socket: Socket): Reply {
        val host = socket.localAddress.hostAddress.orEmpty().substringBefore('%')
        val address = (if (':' in host) "[$host]" else host) + ":" + socket.localPort
        progress.onFileTaken()
        box.put(Event.FileTaken(address))
        val name = CONFIG_PATH.removePrefix("/")
        return ok("application/octet-stream", gsiConfig("http://$address/", token).toByteArray(), "Content-Disposition: attachment; filename=\"$name\"\r\n")
    }

    private fun isMine(packet: String): Boolean = try {
        val theirs = json.decodeFromString(Signed.serializer(), packet).auth.token
        MessageDigest.isEqual(theirs.toByteArray(), token.toByteArray())
    } catch (_: SerializationException) {
        false
    }

    private fun isFromDota(packet: String): Boolean = try {
        json.decodeFromString(FromDota.serializer(), packet).provider.name.startsWith("Dota")
    } catch (_: SerializationException) {
        false
    }

    private fun ok(type: String, body: ByteArray, headers: String = "") =
        Reply("200 OK", "Content-Type: $type\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n$headers", body)

    private fun OutputStream.send(reply: Reply, isLast: Boolean) {
        val connection = if (isLast) "Connection: close\r\n" else ""
        write("HTTP/1.1 ${reply.status}\r\n${reply.headers}${connection}Content-Length: ${reply.body.size}\r\n\r\n".toByteArray() + reply.body)
    }

    /** Closing with unread bytes resets the connection, and the client may never see the answer. */
    private fun Socket.waitForClient() {
        shutdownOutput()
        soTimeout = 500
        val rest = ByteArray(64 * 1024)
        repeat(100) { if (getInputStream().read(rest) < 0) return }
    }

    companion object {
        const val DEFAULT_PORT = 3000
        internal const val CONFIG_PATH = "/gamestate_integration_aboutdota.cfg"
    }
}
