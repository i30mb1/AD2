package n7.ad2.games.internal.games.xo

import n7.ad2.games.internal.data.Settings
import n7.ad2.games.room.GameMode

/** Wins in a row on this phone, against the bot and against friends apart */
internal class XoStore(private val settings: Settings) {

    fun streak(mode: GameMode): XoStreak = XoStreak(settings.int(key(mode)))

    fun save(mode: GameMode, streak: XoStreak) = settings.put(key(mode) to streak.current)

    private fun key(mode: GameMode) = "streak_${mode.name}"

    companion object {
        const val FILE = "games_xo"
    }
}
