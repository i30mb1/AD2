package n7.ad2.games.room

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import n7.ad2.games.room.internal.GuestRoom
import n7.ad2.games.room.internal.HostRoom
import n7.ad2.games.room.internal.WebsocketGuestTransport
import n7.ad2.games.room.internal.WebsocketHostTransport
import n7.ad2.games.room.internal.websocket.WebsocketClient
import n7.ad2.games.room.internal.websocket.WebsocketHub

/**
 * Комнаты поверх websocket в локальной сети (Wi-Fi или группа Wi-Fi Direct).
 * Хост поднимает сервер на bindAddress со случайным портом, порт виден в [RoomState.Waiting]; гости подключаются к нему.
 *
 * @param io каждое подключение держит поток, как у Dispatchers.IO
 */
class WebsocketRoomFactory(private val scope: CoroutineScope, private val io: CoroutineDispatcher) : RoomFactory {

    override fun host(me: Player, bindAddress: String): Room {
        val roomScope = roomScope()
        val transport = WebsocketHostTransport(WebsocketHub(roomScope), roomScope)
        val room = HostRoom(me, transport, roomScope)
        transport.start(bindAddress)
        return room
    }

    override fun join(me: Player, host: String, port: Int): Room {
        val roomScope = roomScope()
        val transport = WebsocketGuestTransport(WebsocketClient(roomScope), roomScope)
        val room = GuestRoom(me, transport, roomScope)
        transport.connect(host, port)
        return room
    }

    /** Свой у каждой комнаты: закрылась - от нее ничего не остается */
    private fun roomScope() = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]) + io)
}
