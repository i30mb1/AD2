package n7.ad2.games.internal.party

import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import n7.ad2.feature.games.xo.domain.DiscoverServicesInNetworkUseCase
import n7.ad2.feature.games.xo.domain.GetNetworkStateUseCase
import n7.ad2.feature.games.xo.domain.RegisterServiceInNetworkUseCase
import n7.ad2.feature.games.xo.domain.WifiDirect
import n7.ad2.games.api.GamesParty
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.room.Player
import n7.ad2.games.room.RoomFactory

internal class PartyFactory @Inject constructor(
    private val roomFactory: RoomFactory,
    private val leaderboardSync: LeaderboardSync,
    private val getNetworkStateUseCase: GetNetworkStateUseCase,
    private val discoverServicesInNetworkUseCase: DiscoverServicesInNetworkUseCase,
    private val registerServiceInNetworkUseCase: RegisterServiceInNetworkUseCase,
    private val wifiDirect: WifiDirect,
) {
    fun create(me: Player, scope: CoroutineScope): GamesParty =
        Party(me, scope, roomFactory, leaderboardSync, getNetworkStateUseCase, discoverServicesInNetworkUseCase, registerServiceInNetworkUseCase, wifiDirect)
}
