package n7.ad2.games.internal.games.guess

import kotlinx.datetime.LocalDate
import n7.ad2.games.internal.data.Settings
import n7.ad2.games.internal.games.show.DailyStreak
import n7.ad2.games.internal.games.show.dayOrNull
import n7.ad2.games.internal.games.show.saved
import n7.ad2.games.internal.games.show.streak

/** The heroes named today as "2026-12-31;Axe;Lina" and the streak, on this phone. */
internal class GuessStore(private val settings: Settings) {

    /** Without tries when the game was not opened on [date] yet */
    fun day(date: LocalDate): GuessDay {
        val parts = settings.string(KEY_DAY).orEmpty().split(SEPARATOR)
        return GuessDay(date, if (dayOrNull(parts.first()) == date) parts.drop(1) else emptyList())
    }

    fun streak(): DailyStreak = settings.streak()

    /** Keeps the day after every try, one that is over moves the streak. */
    fun save(day: GuessDay) {
        val text = (listOf("${day.date}") + day.tries).joinToString(SEPARATOR)
        if (day.isOver) settings.put(KEY_DAY to text, *streak().played(day.date).saved()) else settings.put(KEY_DAY to text)
    }

    companion object {
        const val FILE = "games_guess"
        private const val KEY_DAY = "day"
        private const val SEPARATOR = ";"
    }
}
