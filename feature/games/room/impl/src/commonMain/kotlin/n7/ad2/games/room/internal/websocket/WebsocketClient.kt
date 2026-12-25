package n7.ad2.games.room.internal.websocket

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import n7.ad2.sockets.Connection
import n7.ad2.sockets.ConnectionReader
import n7.ad2.sockets.connectTo
import okio.IOException

private val CONNECT_TIMEOUT = 5.seconds

/**
 * Websocket-клиент гостя комнаты. Всё, что происходит с подключением, идет одной очередью [events] в том порядке,
 * в каком случилось: последнее сообщение хоста перед разрывом (например, отказ) не теряется и приходит раньше [Event.Closed].
 * [scope] - на IO: подключение и чтение блокируют поток. [patience] - сколько ждать первых слов хоста.
 */
internal class WebsocketClient(private val scope: CoroutineScope, private val patience: Duration = 10.seconds) {

    sealed interface Event {
        data object Connected : Event
        data class Text(val text: String) : Event

        /** [failed] - подключиться не удалось вовсе */
        data class Closed(val failed: Boolean) : Event
    }

    private val _events = Channel<Event>(Channel.UNLIMITED)

    /** Один получатель - комната */
    val events: Flow<Event> = _events.receiveAsFlow()

    private val lock = SynchronizedObject()
    private val writing = SynchronizedObject()

    // под lock
    private var connection: Connection? = null
    private var isClosed = false

    /** [host] - имя или адрес; не нашелся - [Event.Closed] с failed, как и без ответа хоста */
    fun connect(host: String, port: Int) {
        scope.launch {
            val connection: Connection
            val input: ConnectionReader
            try {
                connection = connectTo(host, port, CONNECT_TIMEOUT)
                keep(connection)
                connection.sendAtOnce()
                connection.watch()
                connection.setReadTimeout(patience)
                input = ConnectionReader(connection)
                WebSocketHandshake.request(connection, input, host, port)
                // закрыли, пока подключались
                check(!synchronized(lock) { isClosed })
            } catch (e: Exception) {
                close()
                _events.trySend(Event.Closed(failed = true))
                return@launch
            }
            _events.trySend(Event.Connected)
            try {
                while (true) {
                    when (val frame = WebSocketFrames.read(input)) {
                        Frame.Close -> break
                        is Frame.Text -> _events.trySend(Event.Text(frame.text))
                    }
                    // хост ответил, дальше можно и помолчать
                    connection.setReadTimeout(Duration.ZERO)
                }
            } catch (e: Exception) {
                // разрыв или закрытие нами - для комнаты одно и то же
            } finally {
                runCatching { connection.close() }
                _events.trySend(Event.Closed(failed = false))
            }
        }
    }

    /** Блокирует поток до записи; без подключения ничего не делает */
    fun send(text: String) {
        val connection = synchronized(lock) { connection } ?: return
        try {
            synchronized(writing) { connection.write(WebSocketFrames.text(text, WebSocketFrames.newMask())) }
        } catch (e: IOException) {
            close()
        }
    }

    fun close() {
        val connection = synchronized(lock) {
            isClosed = true
            connection
        }
        runCatching { connection?.close() }
    }

    private fun keep(connection: Connection) {
        val isLate = synchronized(lock) {
            this.connection = connection
            isClosed
        }
        // закрыли, пока подключались
        if (isLate) throw IOException("closed").also { connection.close() }
    }
}
