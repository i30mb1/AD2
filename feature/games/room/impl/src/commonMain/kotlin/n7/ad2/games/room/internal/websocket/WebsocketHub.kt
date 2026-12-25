package n7.ad2.games.room.internal.websocket

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import n7.ad2.sockets.Connection
import n7.ad2.sockets.ConnectionReader
import n7.ad2.sockets.Listener
import n7.ad2.sockets.listenOn
import okio.IOException

// каждое подключение держит поток, а порт открыт всей сети; гостей в комнате меньше
private const val MAX_CLIENTS = 16

/**
 * Websocket-сервер на несколько клиентов: у каждого подключения свой номер, его тексты приходят с этим номером.
 * Хост комнаты пересылает через него сообщения между гостями. Подключение без рукопожатия websocket закрывается,
 * не задевая остальных. [scope] - на IO: accept и чтение блокируют поток. [patience] - сколько ждать первых слов клиента.
 */
internal class WebsocketHub(private val scope: CoroutineScope, private val patience: Duration = 10.seconds) {

    sealed interface Status {
        data object Starting : Status
        data class Listening(val port: Int) : Status

        /** [failed] - не удалось занять порт или система его отобрала */
        data class Stopped(val failed: Boolean) : Status
    }

    sealed interface Event {
        data class Opened(val client: Int) : Event
        data class Text(val client: Int, val text: String) : Event
        data class Closed(val client: Int) : Event
    }

    private class Client(val connection: Connection) {
        val writing = SynchronizedObject()
    }

    private val _status = MutableStateFlow<Status>(Status.Starting)
    val status: StateFlow<Status> = _status.asStateFlow()

    private val _events = Channel<Event>(Channel.UNLIMITED)

    /** Один получатель - комната; события не теряются, пока он не подписался */
    val events: Flow<Event> = _events.receiveAsFlow()

    private val lock = SynchronizedObject()

    // под lock
    private var listener: Listener? = null
    private val clients = mutableMapOf<Int, Client>()
    private var lastId = 0
    private var isStopped = false

    /** Занимает свободный порт на [bindAddress] и принимает клиентов до [stop] */
    fun start(bindAddress: String) {
        scope.launch {
            try {
                val listener = listenOn(port = 0, bindAddress)
                if (!keep(listener)) return@launch listener.close()
                while (true) welcome(listener.accept())
            } catch (e: IOException) {
                stop(failed = true)
            }
        }
    }

    /** Блокирует поток до записи; запись в одно подключение из разных потоков идет по очереди */
    fun send(client: Int, text: String) {
        val receiver = synchronized(lock) { clients[client] } ?: return
        try {
            synchronized(receiver.writing) { receiver.connection.write(WebSocketFrames.text(text, mask = null)) }
        } catch (e: IOException) {
            close(client)
        }
    }

    /** Закрывает подключение, клиент получит конец потока, а комната - [Event.Closed] */
    fun close(client: Int) {
        val connection = synchronized(lock) { clients[client] }?.connection ?: return
        runCatching { connection.close() }
    }

    fun stop() = stop(failed = false)

    private fun stop(failed: Boolean) {
        val left = synchronized(lock) {
            if (isStopped) return
            isStopped = true
            _status.value = Status.Stopped(failed)
            clients.values.toList()
        }
        runCatching { listener?.close() }
        left.forEach { runCatching { it.connection.close() } }
    }

    /** @return false - остановили раньше, чем порт нашелся */
    private fun keep(listener: Listener): Boolean = synchronized(lock) {
        if (isStopped) return false
        this.listener = listener
        _status.value = Status.Listening(listener.port)
        true
    }

    private fun welcome(connection: Connection) {
        val id = synchronized(lock) {
            if (isStopped || clients.size == MAX_CLIENTS) null else (++lastId).also { clients[it] = Client(connection) }
        }
        if (id == null) runCatching { connection.close() } else scope.launch { serve(id, connection) }
    }

    private fun serve(id: Int, connection: Connection) {
        var opened = false
        try {
            connection.sendAtOnce()
            connection.watch()
            connection.setReadTimeout(patience)
            val input = ConnectionReader(connection)
            WebSocketHandshake.accept(connection, input)
            opened = true
            _events.trySend(Event.Opened(id))
            while (true) {
                when (val frame = WebSocketFrames.read(input)) {
                    Frame.Close -> break
                    is Frame.Text -> _events.trySend(Event.Text(id, frame.text))
                }
                // поздоровался, дальше может и помолчать
                connection.setReadTimeout(Duration.ZERO)
            }
        } catch (e: Exception) {
            // обрыв, чужой клиент без рукопожатия или закрытие нами - для комнаты одно и то же
        } finally {
            synchronized(lock) { clients.remove(id) }
            runCatching { connection.close() }
            if (opened) _events.trySend(Event.Closed(id))
        }
    }
}
