package n7.ad2.games.internal.games.show

import kotlinx.datetime.LocalDate
import n7.ad2.games.internal.data.Settings

/** The result of today's challenge and the streak, on this phone */
internal class DailyStore(private val settings: Settings) {

    /** null - not played on [date] yet */
    fun result(date: LocalDate): DailyResult? = settings.string(KEY_RESULT)?.let(DailyCodec::decode)?.takeIf { it.date == date }

    fun streak(): DailyStreak = settings.streak()

    /** Keeps the result of the day and moves the streak */
    fun save(result: DailyResult): DailyStreak {
        val streak = streak().played(result.date)
        settings.put(KEY_RESULT to DailyCodec.encode(result), *streak.saved())
        return streak
    }

    companion object {
        const val FILE = "games_daily"
        private const val KEY_RESULT = "result"
    }
}

/** The streak of a daily game, each keeps it in its own file */
internal fun Settings.streak(): DailyStreak = DailyStreak(string(KEY_STREAK_DAY)?.let(::dayOrNull), int(KEY_STREAK_DAYS))

/** The streak for [Settings.put] */
internal fun DailyStreak.saved(): Array<Pair<String, Any>> = arrayOf(KEY_STREAK_DAY to lastDay.toString(), KEY_STREAK_DAYS to days)

/** null - [text] is not a day */
internal fun dayOrNull(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (e: IllegalArgumentException) {
    null
}

private const val KEY_STREAK_DAY = "streak_day"
private const val KEY_STREAK_DAYS = "streak_days"
