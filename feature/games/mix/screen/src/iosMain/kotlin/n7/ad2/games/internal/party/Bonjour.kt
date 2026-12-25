@file:OptIn(ExperimentalForeignApi::class)

package n7.ad2.games.internal.party

import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import n7.ad2.feature.games.xo.domain.DiscoverServicesInNetworkUseCase
import n7.ad2.feature.games.xo.domain.RegisterServiceInNetworkUseCase
import n7.ad2.feature.games.xo.domain.model.Server
import n7.ad2.feature.games.xo.domain.model.SimpleServer
import n7.ad2.sockets.addressText
import n7.ad2.sockets.ipv4
import platform.Foundation.NSData
import platform.Foundation.NSNetService
import platform.Foundation.NSNetServiceBrowser
import platform.Foundation.NSNetServiceBrowserDelegateProtocol
import platform.Foundation.NSNetServiceDelegateProtocol
import platform.darwin.NSObject
import platform.posix.sockaddr_in

// The names of the players in the common Wi-Fi: Android calls it NSD. NSNetService speaks through the run loop
// of the thread it was made on, so everything here is on the main one.

/** The same as on Android, Info.plist has to name it too: else the iPhone finds nobody */
private const val SERVICE_TYPE = "_websocket._tcp."
private const val DOMAIN = "local."

private const val RESOLVE_SECONDS = 5.0

/** The network may be closed until the player answers the question of the phone */
private val TRY_AGAIN = 2.seconds

internal class BonjourPlayers : DiscoverServicesInNetworkUseCase {

    override fun invoke(): Flow<List<Server>> = callbackFlow {
        val search = Search(this) { trySend(it) }
        search.start()
        awaitClose { search.stop() }
    }.flowOn(Dispatchers.Main)

    private class Search(private val scope: CoroutineScope, private val onFound: (List<Server>) -> Unit) :
        NSObject(),
        NSNetServiceBrowserDelegateProtocol,
        NSNetServiceDelegateProtocol {

        private var browser: NSNetServiceBrowser? = null

        // by name; nobody else holds a service while its address is looked up
        private val services = mutableMapOf<String, NSNetService>()
        private val servers = LinkedHashMap<String, Server>()

        fun start() {
            browser = NSNetServiceBrowser().also {
                it.delegate = this
                it.searchForServicesOfType(SERVICE_TYPE, inDomain = DOMAIN)
            }
        }

        fun stop() {
            browser?.delegate = null
            browser?.stop()
            browser = null
            services.values.forEach(::forget)
            services.clear()
        }

        override fun netServiceBrowser(browser: NSNetServiceBrowser, didNotSearch: Map<Any?, *>) = searchAgain()

        override fun netServiceBrowserDidStopSearch(browser: NSNetServiceBrowser) = searchAgain()

        @ObjCSignatureOverride
        override fun netServiceBrowser(browser: NSNetServiceBrowser, didFindService: NSNetService, moreComing: Boolean) {
            services.put(didFindService.name, didFindService)?.let(::forget)
            didFindService.delegate = this
            didFindService.resolveWithTimeout(RESOLVE_SECONDS)
        }

        @ObjCSignatureOverride
        override fun netServiceBrowser(browser: NSNetServiceBrowser, didRemoveService: NSNetService, moreComing: Boolean) {
            services.remove(didRemoveService.name)?.let(::forget)
            if (servers.remove(didRemoveService.name) != null) onFound(servers.values.toList())
        }

        override fun netServiceDidResolveAddress(sender: NSNetService) {
            val addresses = sender.addresses.orEmpty().mapNotNull { (it as? NSData)?.address() }
            // an Android phone hears only IPv4
            val address = addresses.firstOrNull { ipv4(it) != null } ?: addresses.firstOrNull() ?: return
            servers[sender.name] = SimpleServer(sender.name, address, sender.port.toInt())
            onFound(servers.values.toList())
        }

        override fun netService(sender: NSNetService, didNotResolve: Map<Any?, *>) {
            if (sender.name in servers) return
            scope.launch {
                delay(TRY_AGAIN)
                if (services[sender.name] == sender) sender.resolveWithTimeout(RESOLVE_SECONDS)
            }
        }

        private fun searchAgain() {
            scope.launch {
                delay(TRY_AGAIN)
                stop()
                start()
            }
        }

        private fun forget(service: NSNetService) {
            service.delegate = null
            service.stop()
        }
    }
}

private fun NSData.address(): String? = bytes?.takeIf { length >= sizeOf<sockaddr_in>().toULong() }?.let { addressText(it.reinterpret()) }

internal class BonjourAnnouncement : RegisterServiceInNetworkUseCase {

    private var service: NSNetService? = null

    // the service does not hold it
    private var answer: Answer? = null

    override suspend fun register(server: SimpleServer): SimpleServer = withContext(Dispatchers.Main) {
        var name = publish(server)
        while (name == null) {
            delay(TRY_AGAIN)
            name = publish(server)
        }
        SimpleServer(name, server.ip, server.port)
    }

    /** On the main thread */
    override fun unregister() {
        service?.delegate = null
        service?.stop()
        service = null
        answer = null
    }

    /** @return the name in the network: a taken one gets " (2)"; null - the phone did not let */
    private suspend fun publish(server: SimpleServer): String? {
        unregister()
        return suspendCancellableCoroutine { continuation ->
            val answer = Answer(continuation)
            this.answer = answer
            service = NSNetService(DOMAIN, SERVICE_TYPE, server.name, server.port).also {
                it.delegate = answer
                it.publish()
            }
        }
    }

    private class Answer(private val continuation: CancellableContinuation<String?>) :
        NSObject(),
        NSNetServiceDelegateProtocol {

        override fun netServiceDidPublish(sender: NSNetService) = answer(sender.name)

        override fun netService(sender: NSNetService, didNotPublish: Map<Any?, *>) = answer(null)

        private fun answer(name: String?) {
            if (continuation.isActive) continuation.resume(name)
        }
    }
}
