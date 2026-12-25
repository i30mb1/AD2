package n7.ad2.games.api

import kotlinx.coroutines.flow.Flow
import n7.ad2.feature.games.xo.domain.DiscoverServicesInNetworkUseCase
import n7.ad2.feature.games.xo.domain.GetNetworkStateUseCase
import n7.ad2.feature.games.xo.domain.RegisterServiceInNetworkUseCase
import n7.ad2.feature.games.xo.domain.WifiDirect
import n7.ad2.games.room.RoomFactory

/**
 * What the play over the network stands on, each system has its own.
 *
 * @param wifiDirect null - the system has none, only a common Wi-Fi
 * @param bindAddress where the own room listens: every network of the phone
 * @param background null - the system does not stop a hidden app soon
 */
class PartyNetwork(
    internal val roomFactory: RoomFactory,
    internal val getNetworkState: GetNetworkStateUseCase,
    internal val discoverServices: DiscoverServicesInNetworkUseCase,
    internal val registerService: RegisterServiceInNetworkUseCase,
    internal val wifiDirect: WifiDirect?,
    internal val bindAddress: String = "0.0.0.0",
    internal val background: Background? = null,
)

/** A system that stops a hidden app and closes its sockets */
interface Background {
    val isHidden: Flow<Boolean>

    /** A dark screen hides the app as well, and a player may think for longer than the phone waits */
    fun keepScreenOn(isOn: Boolean)

    /**
     * Asks to let the hidden app work a little longer.
     *
     * @param onTimeUp the app is stopped right after it
     * @return ends the work, null - the system does not let
     */
    fun stay(onTimeUp: () -> Unit): (() -> Unit)?
}
