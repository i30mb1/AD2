@file:Suppress("DEPRECATION")

package n7.ad2.feature.games.xo.domain.internal.registrator

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.feature.games.xo.domain.model.Server
import n7.ad2.feature.games.xo.domain.model.SimpleServer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class GetInfoAboutServerUseCase(private val dispatchers: DispatchersProvider, private val logger: Logger) {

    suspend fun resolve(manager: NsdManager, service: NsdServiceInfo): Server = suspendCancellableCoroutine { continuation ->
        when {
            Build.VERSION.SDK_INT >= 34 -> {
                val callback = object : NsdManager.ServiceInfoCallback {
                    override fun onServiceInfoCallbackRegistrationFailed(p0: Int) {
                        logger.log("onServiceInfoCallbackRegistrationFailed")
                        continuation.resumeWithException(Exception("onServiceInfoCallbackRegistrationFailed"))
                    }

                    /** Android may tell about the same phone again before it hears that nobody listens, and at first without an address. */
                    override fun onServiceUpdated(info: NsdServiceInfo) {
                        val address = info.hostAddresses.firstOrNull()?.hostAddress
                        if (address == null || !continuation.isActive) return
                        manager.unregisterServiceInfoCallback(this)
                        continuation.resume(SimpleServer(info.serviceName, address, info.port))
                    }

                    override fun onServiceLost() {
                        logger.log("onServiceLost")
                    }
                    override fun onServiceInfoCallbackUnregistered() {
                        logger.log("onServiceInfoCallbackUnregistered")
                    }
                }
                // one word after another: two at once would both find the one who waits
                manager.registerServiceInfoCallback(service, dispatchers.Default.limitedParallelism(1).asExecutor(), callback)
                continuation.invokeOnCancellation { manager.unregisterServiceInfoCallback(callback) }
            }

            else -> {
                val callback = object : NsdManager.ResolveListener {
                    override fun onResolveFailed(p0: NsdServiceInfo, p1: Int) {
                        continuation.resumeWithException(Exception("onServiceInfoCallbackRegistrationFailed"))
                    }

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val server = SimpleServer(
                            info.serviceName,
                            info.host.hostAddress!!,
                            info.port,
                        )
                        continuation.resume(server)
                    }
                }
                manager.resolveService(service, callback)
            }
        }
    }
}
