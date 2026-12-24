package n7.ad2.companion.server

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import n7.ad2.companion.server.GsiServer.Event

/** Holds at most one event of each kind for the reader: a slow one misses old packets, but never that the page was opened. */
internal class EventBox {

    private val lock = SynchronizedObject()
    private val signal = Channel<Unit>(Channel.CONFLATED)
    private var page: Event? = null
    private var file: Event? = null
    private var packet: Event? = null
    private var oldFile: Event? = null

    val events: Flow<Event> = flow {
        while (true) {
            while (true) emit(take() ?: break)
            signal.receive()
        }
    }

    fun put(event: Event) {
        synchronized(lock) {
            when (event) {
                is Event.PageOpened -> page = event
                is Event.FileTaken -> file = event
                is Event.Packet -> packet = event
                is Event.OldFile -> oldFile = event
            }
        }
        signal.trySend(Unit)
    }

    private fun take(): Event? = synchronized(lock) {
        page?.also { page = null } ?: file?.also { file = null } ?: packet?.also { packet = null } ?: oldFile?.also { oldFile = null }
    }
}
