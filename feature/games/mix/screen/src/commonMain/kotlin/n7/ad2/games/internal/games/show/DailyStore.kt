package n7.ad2.games.internal.games.show

import kotlinx.datetime.LocalDate
import n7.ad2.games.internal.data.Settings

/** The result of today's challenge and the streak, on this phone */
internal class DailyStore(private val settings: Settings) {

    /** null - not played on [date] yet */
    fun result(date: LocalDate): DailyResult? = settings.string(KEY_RESULT)?.let(DailyCodec::decode)?.takeIf { it.date == date }

    fun streak(): DailyStreak {
        val lastDay = settings.string(KEY_STREAK_DAY)?.let { day ->
            try {
                LocalDate.parse(day)
            } catch (e: IllegalArgumentException) {
                null
            }
        }
        return DailyStreak(lastDay, settings.int(KEY_STREAK_DAYS))
    }

    /** Keeps the result of the day and moves the streak */
    fun save(result: DailyResult): DailyStreak {
        val streak = streak().played(result.date)
        settings.put(KEY_RESULT to DailyCodec.encode(result), KEY_STREAK_DAY to streak.lastDay.toString(), KEY_STREAK_DAYS to streak.days)
        return streak
    }

    companion object {
        const val FILE = "games_daily"
        private const val KEY_RESULT = "result"
        private const val KEY_STREAK_DAY = "streak_day"
        private const val KEY_STREAK_DAYS = "streak_days"
    }
}
