package n7.ad2.tournaments.internal

import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import n7.ad2.tournaments.domain.model.TournamentMatch

internal sealed interface MatchDay {
    data object Today : MatchDay
    data object Tomorrow : MatchDay

    /** [date] in digits, "30.10". */
    data class Date(val date: String) : MatchDay

    /** The site gave no start time. */
    data object Unknown : MatchDay
}

/** [hours] is the start time without the date, empty when the site gave none. */
internal data class TimedMatch(val match: TournamentMatch, val hours: String)

internal data class DayMatches(val day: MatchDay, val matches: List<TimedMatch>)

/**
 * Upcoming matches by day, in the order of the schedule.
 *
 * @param zone of the phone, the days and the hours are told in it
 */
internal fun groupByDay(matches: List<TournamentMatch>, today: LocalDate, zone: TimeZone): List<DayMatches> {
    val tomorrow = today.plus(1, DateTimeUnit.DAY)
    val days = LinkedHashMap<MatchDay, MutableList<TimedMatch>>()
    matches.forEach { match ->
        val start = match.startSeconds?.let { Instant.fromEpochSeconds(it).toLocalDateTime(zone) }
        val day = when (val date = start?.date) {
            null -> MatchDay.Unknown
            today -> MatchDay.Today
            tomorrow -> MatchDay.Tomorrow
            else -> MatchDay.Date("${twoDigits(date.day)}.${twoDigits(date.month.number)}")
        }
        days.getOrPut(day) { mutableListOf() }.add(TimedMatch(match, start?.run { "${twoDigits(hour)}:${twoDigits(minute)}" }.orEmpty()))
    }
    // matches without a time have no place on a timeline, they go after it
    return days.entries.sortedBy { it.key == MatchDay.Unknown }.map { DayMatches(it.key, it.value) }
}

private fun twoDigits(number: Int): String = number.toString().padStart(2, '0')

/** Index of a color for every tournament, in the order they appear: matches of one tournament are found by their color. */
internal fun tournamentColors(tournaments: List<String>, paletteSize: Int): Map<String, Int> =
    tournaments.distinct().withIndex().associate { (index, tournament) -> tournament to index % paletteSize }
