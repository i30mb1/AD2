package n7.ad2.games.room.internal

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import n7.ad2.games.room.internal.websocket.WebsocketClient

/** [scope] - комнаты, вместе с ней он и заканчивается */
internal class WebsocketGuestTransport(private val client: WebsocketClient, private val scope: CoroutineScope) : Transport {

    override val events: Flow<TransportEvent> = client.events.map { event ->
        when (event) {
            WebsocketClient.Event.Connected -> TransportEvent.Connected
            is WebsocketClient.Event.Text -> TransportEvent.Text(event.text)
            is WebsocketClient.Event.Closed -> TransportEvent.Closed(event.failed)
        }
    }

    private val outgoing = OutgoingQueue(scope)

    fun connect(host: String, port: Int) = client.connect(host, port)

    override fun send(text: String) = outgoing.post { client.send(text) }

    // после уже поставленного в очередь: Leave дойдет до хоста раньше, чем закроется соединение
    override fun close() = outgoing.finish {
        client.close()
        scope.cancel()
    }
}
