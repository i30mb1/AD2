package n7.ad2.tournaments.internal

import java.time.LocalDate
import n7.ad2.tournaments.internal.data.MatchStatus
import n7.ad2.tournaments.internal.data.MatchTeam
import n7.ad2.tournaments.internal.data.TournamentMatch
import n7.ad2.tournaments.internal.match.GameMap
import n7.ad2.tournaments.internal.match.openGame
import org.junit.Assert.assertEquals
import org.junit.Test

/** The schedule reads as a timeline: what is today, what is tomorrow, and which matches belong to one tournament. */
class MatchDaysTest {

    private val today = LocalDate.of(2026, 12, 31)

    private fun match(time: String?, tournament: String = "DreamLeague") =
        TournamentMatch("url-$time-$tournament", tournament, "", MatchTeam("A", ""), MatchTeam("B", ""), MatchStatus.UPCOMING, null, time)

    @Test
    fun `upcoming matches are grouped by day in the order of the schedule`() {
        val days = groupByDay(listOf(match("13:50 31.12"), match("16:00 31.12"), match("07:00 01.01"), match("09:00 03.01")), today)

        assertEquals(listOf(MatchDay.Today, MatchDay.Tomorrow, MatchDay.Date("03.01")), days.map { it.day })
        assertEquals(listOf(2, 1, 1), days.map { it.matches.size })
    }

    @Test
    fun `the time of a match is shown without its date, the day title already says it`() {
        val days = groupByDay(listOf(match("13:50 31.12")), today)

        assertEquals("13:50", days.single().matches.single().hours)
    }

    @Test
    fun `a match without a start time is kept, in a group of its own after the dated ones`() {
        val days = groupByDay(listOf(match(null), match("13:50 31.12")), today)

        assertEquals(listOf(MatchDay.Today, MatchDay.Unknown), days.map { it.day })
    }

    @Test
    fun `matches of one tournament share a color, the next tournament takes the next one and the colors go round`() {
        val colors = tournamentColors(listOf("A", "B", "A", "C", "D"), paletteSize = 3)

        assertEquals(mapOf("A" to 0, "B" to 1, "C" to 2, "D" to 0), colors)
    }

    @Test
    fun `the game that is being played is the open one, of a finished match the last one`() {
        fun game(number: Int, isFinished: Boolean) = GameMap(number, isFinished, null, 0, 0, 0, emptyList(), emptyList())

        assertEquals(1, openGame(listOf(game(1, true), game(2, false), game(3, false))))
        assertEquals(1, openGame(listOf(game(1, true), game(2, true))))
        assertEquals(0, openGame(emptyList()))
    }
}
