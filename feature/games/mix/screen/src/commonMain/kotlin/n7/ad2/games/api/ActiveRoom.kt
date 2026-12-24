package n7.ad2.games.api

import kotlin.concurrent.Volatile
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Room

/**
 * Комната сессии нужна и экрану игры; фрагменты пересоздаются, поэтому держим ее на уровне процесса.
 * Владелец комнаты - [GamesParty]: экран игры ее не закрывает, а только заканчивает игру.
 * [startedAt] - момент старта матча (elapsedRealtime), общий у обоих игроков.
 * [rematch] - «Ещё раз» с экрана итогов: список игр выберет эту игру снова.
 */
object ActiveRoom {

    @Volatile internal var room: Room? = null
        private set

    @Volatile internal var mode: GameMode = GameMode.SOLO
        private set

    @Volatile internal var startedAt: Long = 0
        private set

    @Volatile private var rematch: Pick? = null

    fun set(room: Room, mode: GameMode, startedAt: Long) {
        this.room = room
        this.mode = mode
        this.startedAt = startedAt
    }

    fun clear() {
        room = null
        mode = GameMode.SOLO
        rematch = null
    }

    internal fun requestRematch(pick: Pick) {
        rematch = pick
    }

    internal fun takeRematch(): Pick? = rematch.also { rematch = null }
}
