package n7.ad2.companion.internal

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import n7.ad2.companion.server.GsiServer
import n7.ad2.companion.server.LanAddress

/** The way from the computer to the phone, as the view model needs it. */
internal interface DotaLink {
    val events: Flow<GsiServer.Event>

    /** null while the phone does not listen. */
    val port: StateFlow<Int?>

    /** The file with the key may be taken now. */
    var isFileGiven: Boolean

    fun start(preferredPort: Int)
    fun stop()

    /** Address of the phone in the local network, null when it is in none. Blocks for a moment. */
    fun findHost(): String?
}

internal class ServerLink(dispatcher: CoroutineDispatcher, token: String) : DotaLink {

    // lives until stop(): the sockets must be closed even when the screen is already gone
    private val server = GsiServer(CoroutineScope(SupervisorJob()), dispatcher, token)

    override val events = server.events
    override val port = server.port
    override var isFileGiven by server::isFileGiven
    override fun start(preferredPort: Int) = server.start(preferredPort)
    override fun stop() = server.stop()
    override fun findHost(): String? = LanAddress.choose(LanAddress.read())
}
