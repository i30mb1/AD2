package n7.ad2.games.internal.party

import com.google.common.truth.Truth
import java.net.InetAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import n7.ad2.feature.games.xo.domain.DiscoverServicesInNetworkUseCase
import n7.ad2.feature.games.xo.domain.GetNetworkStateUseCase
import n7.ad2.feature.games.xo.domain.RegisterServiceInNetworkUseCase
import n7.ad2.feature.games.xo.domain.WifiDirect
import n7.ad2.feature.games.xo.domain.model.NetworkState
import n7.ad2.feature.games.xo.domain.model.Server
import n7.ad2.feature.games.xo.domain.model.SimpleServer
import n7.ad2.feature.games.xo.domain.model.WifiDirectRoom
import n7.ad2.games.api.NearbyPlayer
import n7.ad2.games.api.PartyNetwork
import n7.ad2.games.api.PartyState
import n7.ad2.games.api.Via
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.games.room.WebsocketRoomFactory
import org.junit.After
import org.junit.Test

/** Three phones on the loopback: the real rooms over websocket, the network and Wi-Fi Direct faked */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PartyRoomTest {

    // the party lives on one thread as on the main one
    private val partyThread = newSingleThreadContext("party")
    private val partyScope = CoroutineScope(SupervisorJob() + partyThread)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val roomFactory = WebsocketRoomFactory(ioScope, Dispatchers.IO)
    private val parties = mutableListOf<Party>()

    private object NoRecords : LeaderboardRepository {
        override fun observe(gameId: String, mode: GameMode): Flow<List<Record>> = emptyFlow()
        override suspend fun all(): List<Record> = emptyList()
        override suspend fun submit(record: Record): Boolean = false
        override suspend fun merge(records: List<Record>): List<Record> = emptyList()
    }

    private object Loopback : GetNetworkStateUseCase {
        override fun invoke(): Flow<NetworkState> = flowOf(NetworkState.Connected(InetAddress.getLoopbackAddress().hostAddress.orEmpty()))
    }

    private object NobodyAround : DiscoverServicesInNetworkUseCase {
        override fun invoke(): Flow<List<Server>> = flowOf(emptyList())
    }

    private object NoNsd : RegisterServiceInNetworkUseCase {
        override suspend fun register(server: SimpleServer): SimpleServer = server
        override fun unregister() = Unit
    }

    private object NoWifiDirect : WifiDirect {
        override suspend fun advertise(name: String, port: Int, playerId: String): Boolean = false
        override fun discover(): Flow<List<WifiDirectRoom>> = flowOf(emptyList())
        override suspend fun connect(deviceAddress: String): String? = null
        override fun release() = Unit
    }

    private suspend fun party(id: String, name: String): Party = onParty {
        Party(Player(id, name), partyScope, Dispatchers.IO, PartyNetwork(roomFactory, Loopback, NobodyAround, NoNsd, NoWifiDirect), LeaderboardSync(NoRecords, partyScope), clock = { 0L })
            .also { parties += it; it.setVisible(true) }
    }

    private suspend fun <T> onParty(block: () -> T): T = withContext(partyThread) { block() }

    private suspend fun Party.awaitState(check: (PartyState) -> Boolean): PartyState = withTimeout(10_000) { state.first(check) }

    private suspend fun Party.address(): String = requireNotNull(awaitState { it.myAddress != null }.myAddress)

    private suspend fun Party.awaitPlayers(count: Int) = awaitState { it.session?.players?.size == count }

    /** What the party asked of the network, in order */
    private class Asked : DiscoverServicesInNetworkUseCase, RegisterServiceInNetworkUseCase {
        val calls = CopyOnWriteArrayList<String>()

        override fun invoke(): Flow<List<Server>> = flow {
            calls += "look"
            emit(emptyList())
        }

        override suspend fun register(server: SimpleServer): SimpleServer = server.also { calls += "announce" }

        override fun unregister() {
            calls += "silence"
        }

        suspend fun await(count: Int): List<String> = withTimeout(10_000) {
            while (calls.size < count) delay(10)
            calls.toList()
        }
    }

    @After
    fun tearDown() = runBlocking<Unit> {
        onParty { parties.forEach { it.release() } }
        partyScope.cancel()
        ioScope.cancel()
        partyThread.close()
    }

    @Test(timeout = 30_000)
    fun `once the local network is allowed the players are looked for and called anew`() = runBlocking<Unit> {
        val asked = Asked()
        val party = onParty {
            Party(Player("h", "Host"), partyScope, Dispatchers.IO, PartyNetwork(roomFactory, Loopback, asked, asked, NoWifiDirect), LeaderboardSync(NoRecords, partyScope), clock = { 0L })
                .also { parties += it; it.setVisible(true) }
        }
        Truth.assertThat(asked.await(2)).containsExactly("look", "announce")
        asked.calls.clear()

        onParty { party.onPermissions(wifiDirect = false, localNetwork = false) }
        onParty { party.onPermissions(wifiDirect = false, localNetwork = true) }
        Truth.assertThat(asked.await(3)).containsExactly("silence", "look", "announce")

        // the same answer once more: nothing to do
        asked.calls.clear()
        onParty { party.onPermissions(wifiDirect = false, localNetwork = true) }
        delay(200)
        Truth.assertThat(asked.calls).isEmpty()
    }

    /** The host and two guests in one room */
    private suspend fun room(): Triple<Party, Party, Party> {
        val host = party("h", "Host")
        val anna = party("a", "Anna")
        val boris = party("b", "Boris")
        val address = host.address()
        onParty { anna.joinManual(address) }
        anna.awaitPlayers(2)
        onParty { boris.joinManual(address) }
        listOf(host, anna, boris).forEach { it.awaitPlayers(3) }
        return Triple(host, anna, boris)
    }

    @Test(timeout = 30_000)
    fun `guests come into the room of the host, the pick and the readiness go around and the start opens the game everywhere`() = runBlocking<Unit> {
        val (host, anna, boris) = room()
        Truth.assertThat(host.state.value.session?.isHost).isTrue()
        Truth.assertThat(anna.state.value.session?.players?.map { it.id }).containsExactly("h", "a", "b").inOrder()

        onParty { host.pick("show", GameMode.COOP) }
        anna.awaitState { it.session?.lobby?.gameId == "show" && it.session?.lobby?.mode == GameMode.COOP }
        onParty {
            anna.setReady(true)
            boris.setReady(true)
        }
        host.awaitState { it.session?.lobby?.ready == setOf("a", "b") }
        boris.awaitState { it.session?.lobby?.ready == setOf("a", "b") }

        val opened = listOf(host, anna, boris).map { party -> async { withTimeout(10_000) { party.openGame.first() } } }
        delay(100)
        onParty { host.start() }
        val games = opened.map { it.await() }

        Truth.assertThat(games.map { it.gameId }.toSet()).containsExactly("show")
        Truth.assertThat(games.map { it.seed }.toSet()).hasSize(1)
        Truth.assertThat(games.first().players.map { it.id }).containsExactly("h", "a", "b").inOrder()
        // the next game asks everyone to be ready again
        host.awaitState { it.session?.lobby?.ready?.isEmpty() == true }
    }

    @Test(timeout = 30_000)
    fun `a game for two does not start with three and does once one of them leaves`() = runBlocking<Unit> {
        val (host, anna, boris) = room()

        onParty {
            host.pick("xo", GameMode.VERSUS)
        }
        boris.awaitState { it.session?.lobby?.gameId == "xo" }
        onParty {
            anna.setReady(true)
            boris.setReady(true)
        }
        host.awaitState { it.session?.lobby?.ready == setOf("a", "b") }
        onParty { host.start() }
        delay(300)
        Truth.assertThat(onParty { host.state.value.session?.players?.size }).isEqualTo(3)

        onParty { boris.leave() }
        host.awaitPlayers(2)
        anna.awaitPlayers(2)
        val opened = async { withTimeout(10_000) { anna.openGame.first() } }
        delay(100)
        onParty { host.start() }

        Truth.assertThat(opened.await().gameId).isEqualTo("xo")
    }

    @Test(timeout = 30_000)
    fun `the host leaving sends the guests back to the list`() = runBlocking<Unit> {
        val (host, anna, boris) = room()

        onParty { host.leave() }

        anna.awaitState { it.session == null }
        boris.awaitState { it.session == null }
        Truth.assertThat(onParty { host.state.value.session }).isNull()
    }

    @Test(timeout = 30_000)
    fun `all guests leaving leave the host alone and the room open for the next ones`() = runBlocking<Unit> {
        val (host, anna, boris) = room()
        val address = host.address()

        onParty {
            anna.leave()
            boris.leave()
        }
        host.awaitState { it.session == null }
        onParty { anna.joinManual(address) }

        host.awaitPlayers(2)
        Truth.assertThat(anna.awaitPlayers(2).session?.host?.id).isEqualTo("h")
    }

    @Test(timeout = 30_000)
    fun `two who press play at the same time meet in the room of the bigger id`() = runBlocking<Unit> {
        val anna = party("a", "Anna")
        val boris = party("b", "Boris")
        val toAnna = anna.address()
        val toBoris = boris.address()

        onParty {
            anna.play(nearby("b", toBoris))
            boris.play(nearby("a", toAnna))
        }

        for (party in listOf(anna, boris)) Truth.assertThat(party.awaitState { it.session?.host?.id == "b" && it.session?.players?.size == 2 }.failure).isNull()
        delay(500)
        for (party in listOf(anna, boris)) Truth.assertThat(party.state.value.session?.players?.map { it.id }).containsExactly("b", "a").inOrder()
    }

    @Test(timeout = 30_000)
    fun `a phone without Wi-Fi Direct is looked for and played with in the Wi-Fi`() = runBlocking<Unit> {
        val host = onParty {
            Party(Player("h", "iPhone"), partyScope, Dispatchers.IO, PartyNetwork(roomFactory, Loopback, NobodyAround, NoNsd, wifiDirect = null, bindAddress = "::"), LeaderboardSync(NoRecords, partyScope), clock = { 0L })
                .also { parties += it; it.setVisible(true); it.onPermissions(wifiDirect = true, localNetwork = true) }
        }
        val anna = party("a", "Anna")
        val address = host.address()

        onParty { anna.joinManual(address) }

        host.awaitPlayers(2)
        Truth.assertThat(host.state.value.hasWifiDirect).isFalse()
        Truth.assertThat(anna.state.value.hasWifiDirect).isTrue()
        onParty { host.leave() }
        anna.awaitState { it.session == null }
    }

    /** The phone answers late, the screen is gone by then: a name left in the network would call the others to a closed room */
    @Test(timeout = 30_000)
    fun `an announcement that is not finished is called off with the screen`() = runBlocking<Unit> {
        val started = CompletableDeferred<Unit>()
        val calledOff = CompletableDeferred<Unit>()
        val slow = object : RegisterServiceInNetworkUseCase {
            override suspend fun register(server: SimpleServer): SimpleServer = try {
                started.complete(Unit)
                awaitCancellation()
            } finally {
                calledOff.complete(Unit)
            }

            override fun unregister() = Unit
        }
        val party = onParty {
            Party(Player("h", "Host"), partyScope, Dispatchers.IO, PartyNetwork(roomFactory, Loopback, NobodyAround, slow, NoWifiDirect), LeaderboardSync(NoRecords, partyScope), clock = { 0L })
                .also { parties += it; it.setVisible(true) }
        }
        started.await()

        onParty { party.setVisible(false) }

        withTimeout(5_000) { calledOff.await() }
    }

    private fun nearby(id: String, address: String) = NearbyPlayer(id, id, Via.WIFI, address.substringBefore(":"), address.substringAfter(":").toInt(), deviceAddress = null)
}
