package n7.ad2.games.api

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import n7.ad2.games.internal.data.maxPlayersOf
import n7.ad2.games.internal.data.modesOf
import n7.ad2.games.room.CloseReason
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.games.room.RoomState

enum class Via { WIFI, DIRECT }

/** Игрок рядом: по Wi-Fi известен ip, по Wi-Fi Direct - адрес устройства (ip станет известен после входа в группу) */
@Immutable
data class NearbyPlayer(val id: String, val name: String, val via: Via, val ip: String?, val port: Int, val deviceAddress: String?)

/** Игра и режим: «Ещё раз» с экрана итогов выбирает их снова */
@Immutable
data class Pick(val gameId: String, val mode: GameMode)

/**
 * Комната с другими игроками: [players] - хост первый, гости в порядке входа; [lobby] - игра, которую выбрал хост,
 * и кто к ней готов; [via] null - к нам вошли сами, транспорт неизвестен.
 */
@Immutable
data class Session(val players: List<Player>, val meId: String, val lobby: Lobby, val via: Via?) {
    val host: Player get() = players.first()
    val isHost: Boolean get() = host.id == meId
    val meReady: Boolean get() = lobby.isReady(meId, players)
}

/** Почему не удалось войти в комнату */
enum class PartyFailure {
    CONNECTION, FULL, BUSY, VERSION;

    companion object {
        fun of(reason: CloseReason): PartyFailure = when (reason) {
            CloseReason.FULL -> FULL
            CloseReason.BUSY -> BUSY
            CloseReason.VERSION_MISMATCH -> VERSION
            else -> CONNECTION
        }
    }
}

/**
 * @param connecting после play(), пока не вошли или не упали
 * @param myAddress "ip:port" своей комнаты для ручного подключения, null без Wi-Fi
 * @param wifiDirect нас видно по Wi-Fi Direct
 * @param hasWifiDirect без него (на iPhone) играют только в одной Wi-Fi сети
 */
@Immutable
data class PartyState(
    val nearby: List<NearbyPlayer> = emptyList(),
    val session: Session? = null,
    val connecting: Boolean = false,
    val failure: PartyFailure? = null,
    val myAddress: String? = null,
    val wifiDirect: Boolean = false,
    val hasWifiDirect: Boolean = true,
)

/**
 * Игра комнаты и кто к ней готов. Игру и режим выбирает хост, гости жмут «Готов»; новый выбор хоста снимает готовность
 * у всех. Хост всегда готов, [ready] - id готовых гостей.
 */
@Immutable
data class Lobby(val gameId: String? = null, val mode: GameMode = GameMode.VERSUS, val ready: Set<String> = emptySet()) {

    fun pick(gameId: String, mode: GameMode): Lobby = if (gameId == this.gameId && mode == this.mode) this else Lobby(gameId, mode)

    fun ready(playerId: String, isReady: Boolean): Lobby = copy(ready = if (isReady) ready + playerId else ready - playerId)

    /** [players] - хост первый */
    fun isReady(playerId: String, players: List<Player>): Boolean = playerId == players.firstOrNull()?.id || playerId in ready

    fun readyCount(players: List<Player>): Int = players.count { isReady(it.id, players) }

    /** Игра выбрана, подходит всем в комнате по числу игроков и режиму, и все готовы */
    fun canStart(players: List<Player>): Boolean {
        val gameId = gameId ?: return false
        return players.size in 2..maxPlayersOf(gameId) && mode in modesOf(gameId) && readyCount(players) == players.size
    }

    /** После игры каждый снова жмет «Готов» */
    fun reset(): Lobby = copy(ready = emptySet())

    /** Ушедшие не готовы */
    fun forPlayers(players: List<Player>): Lobby = copy(ready = ready.filterTo(mutableSetOf()) { id -> players.any { it.id == id } })
}

/** Игра по сети за списком игр; без нее есть только соло. Все вызовы - на главном потоке. */
interface GamesParty {
    val state: StateFlow<PartyState>

    /** Комната начала игру */
    val openGame: Flow<RoomState.Playing>

    fun setVisible(visible: Boolean)

    /** @param localNetwork the phones in the same Wi-Fi may be spoken to */
    fun onPermissions(wifiDirect: Boolean, localNetwork: Boolean)
    fun play(player: NearbyPlayer)

    /** @param address "ip:port" */
    fun joinManual(address: String)
    fun pick(gameId: String, mode: GameMode)
    fun setReady(ready: Boolean)
    fun start()

    /** «Ещё раз» с экрана итогов */
    fun rematch(pick: Pick)
    fun leave()
    fun release()
}
