package n7.ad2.tournaments.internal

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.plus
import n7.ad2.tournaments.domain.model.TournamentMatch

internal sealed interface MatchDay {
    data object Today : MatchDay
    data object Tomorrow : MatchDay

    /** [date] as the site writes it, "30.10". */
    data class Date(val date: String) : MatchDay

    /** The site gave no start time. */
    data object Unknown : MatchDay
}

/** [hours] is the start time without the date, empty when the site gave none. */
internal data class TimedMatch(val match: TournamentMatch, val hours: String)

internal data class DayMatches(val day: MatchDay, val matches: List<TimedMatch>)

/**
 * Upcoming matches by day, in the order of the schedule. The time of an upcoming match is "13:50 30.10": the date
 * has no year, so today and tomorrow are found by comparing it with the same two digits of [today].
 */
internal fun groupByDay(matches: List<TournamentMatch>, today: LocalDate): List<DayMatches> {
    val todayText = today.asOnSite()
    val tomorrowText = today.plus(1, DateTimeUnit.DAY).asOnSite()
    val days = LinkedHashMap<MatchDay, MutableList<TimedMatch>>()
    matches.forEach { match ->
        val parts = match.time.orEmpty().split(' ').filter { it.isNotBlank() }
        val day = when (val date = parts.getOrNull(1)) {
            null -> MatchDay.Unknown
            todayText -> MatchDay.Today
            tomorrowText -> MatchDay.Tomorrow
            else -> MatchDay.Date(date)
        }
        days.getOrPut(day) { mutableListOf() }.add(TimedMatch(match, if (day == MatchDay.Unknown) "" else parts[0]))
    }
    // matches without a time have no place on a timeline, they go after it
    return days.entries.sortedBy { it.key == MatchDay.Unknown }.map { DayMatches(it.key, it.value) }
}

/** "30.10" */
private fun LocalDate.asOnSite(): String = "${day.toString().padStart(2, '0')}.${month.number.toString().padStart(2, '0')}"

/** Index of a color for every tournament, in the order they appear: matches of one tournament are found by their color. */
internal fun tournamentColors(tournaments: List<String>, paletteSize: Int): Map<String, Int> =
    tournaments.distinct().withIndex().associate { (index, tournament) -> tournament to index % paletteSize }
