package n7.ad2.feature.games.xo.domain.internal.registrator

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import n7.ad2.feature.games.xo.domain.GetNetworkStateUseCase
import n7.ad2.feature.games.xo.domain.model.NetworkState

internal class GetNetworkStateUseCaseImpl(context: Context) : GetNetworkStateUseCase {

    private val connectivityManager: ConnectivityManager by lazy { context.getSystemService(ConnectivityManager::class.java)!! }

    override fun invoke(): Flow<NetworkState> = callbackFlow {
        val networkStateCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) = connected(connectivityManager.getLinkProperties(network))

            // у только что появившейся сети адресов может ещё не быть — они приходят сюда
            override fun onLinkPropertiesChanged(network: android.net.Network, linkProperties: LinkProperties) = connected(linkProperties)

            private fun connected(properties: LinkProperties?) {
                val address = deviceAddressOf(properties)?.hostAddress ?: return
                trySend(NetworkState.Connected(address))
            }

            override fun onLost(network: android.net.Network) {
                trySend(NetworkState.Disconnected)
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, networkStateCallback)
        awaitClose { connectivityManager.unregisterNetworkCallback(networkStateCallback) }
    }
        .onStart { emit(NetworkState.Disconnected) }
        .distinctUntilChanged()
}
