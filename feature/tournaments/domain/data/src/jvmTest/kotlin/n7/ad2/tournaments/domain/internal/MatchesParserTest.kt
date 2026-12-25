package n7.ad2.tournaments.domain.internal

import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.MatchTeam
import n7.ad2.tournaments.domain.model.TournamentMatch
import org.junit.Assert.assertEquals
import org.junit.Test

/** The markup is the one of the site, only the parts nobody reads are left out. */
class MatchesParserTest {

    private fun item(id: Int, time: String, mobileTime: String = "") = """<div class="list-match-item"><div class="cybersport-matches__matches-match">
        <a href="/esport/dota2/tournament/1237-cis-battle-5/" class="cybersport-matches__matches-left"><img  data-title-tooltipe="CIS Battle 5" src="/img/esport/tournament_mini/1237.webp?17" alt="img"></a>
        <div class="time_block_mobile cybersport-matches__time">$mobileTime</div>
        <a class="cybersport-matches__matches-match-wrap mod-odds"
            href="/esport/dota2/match/$id/">
            <div class="cybersport-matches__matches-block cybersport-matches__matches-block-left">
                <div class="cybersport-matches__matches-block-wrap"><p class="cybersport-matches__matches-name">Team Spirit &amp; Co </p></div>
                <img class="cybersport-matches__matches-team"                         src="/img/esport/team/6874.webp?1761973912" alt="team">
            </div>
            <div class="cybersport-matches__matches-time">$time</div>
            <div class="cybersport-matches__matches-block cybersport-matches__matches-block-right">
                <img class="cybersport-matches__matches-team" src="https://cdn/142476.webp" alt="team">
                <div class="cybersport-matches__matches-block-wrap"><p class="cybersport-matches__matches-name">ggsel</p></div>
            </div>
        </a></div></div>"""

    private val live = item(
        1,
        """<div class="live"><div class="date">
            <span class="cybersport-matches__matches-games-count">
                    Игра 1/3                                </span>
            <span class="esport-match-duration-dynamic" data-value="">   +19:40 </span></div></div>""",
    )
    private val upcoming = item(2, """<div class="time"> 13:50 30.10 </div>""")
    private val finished = item(3, """<span class="score"> 2:1     </span>""", mobileTime = "<span>2 час. назад</span>")

    private fun parse(vararg items: String) = MatchesParser.parse("<html><body>${items.joinToString("\n")}</body></html>", nowSeconds = 1_793_300_000)

    @Test
    fun `a match has its address, its tournament and its teams`() {
        assertEquals(
            TournamentMatch(
                url = "https://dota2.ru/esport/dota2/match/2/",
                tournament = "CIS Battle 5",
                tournamentLogoUrl = "https://dota2.ru/img/esport/tournament_mini/1237.webp?17",
                team1 = MatchTeam("Team Spirit & Co", "https://dota2.ru/img/esport/team/6874.webp?1761973912"),
                team2 = MatchTeam("ggsel", "https://cdn/142476.webp"),
                status = MatchStatus.UPCOMING,
                score = null,
                time = "13:50 30.10",
                startSeconds = 1_793_357_400,
            ),
            parse(upcoming).single(),
        )
    }

    /** The site writes the time of Moscow and no year. */
    @Test
    fun `the year of a match is the one that brings it closest to now`() {
        fun start(time: String, now: Long) = MatchesParser.parse(item(2, """<div class="time">$time</div>"""), now).single().startSeconds
        val christmas = 1_798_210_800L
        assertEquals(christmas, start("18:00 25.12", now = christmas - 1920))
        assertEquals("the first of January is the next year", christmas + 7 * 86_400, start("18:00 01.01", now = christmas))
        assertEquals("the last evening is the year before", christmas + 6 * 86_400, start("18:00 31.12", now = christmas + 8 * 86_400))
        assertEquals(listOf(null, null, null), listOf("18:00", "25:00 25.12", "18:00 31.02").map { start(it, christmas) })
    }

    @Test
    fun `a match that is on has the number of its game and how long it goes`() {
        val match = parse(live).single()
        assertEquals(listOf(MatchStatus.LIVE, null, "Игра 1/3 · +19:40"), listOf(match.status, match.score, match.time))
    }

    @Test
    fun `a finished match has its score and how long ago it was`() {
        val match = parse(finished).single()
        assertEquals(listOf(MatchStatus.FINISHED, "2:1", "2 час. назад"), listOf(match.status, match.score, match.time))
    }

    @Test
    fun `a match without a time is an upcoming one`() {
        assertEquals(listOf(MatchStatus.UPCOMING, null), parse(item(4, "")).single().let { listOf(it.status, it.time) })
    }

    @Test
    fun `what is not a match is left out`() {
        assertEquals(1, parse("""<div class="list-match-item">Ad</div>""", """<div class="list-match-item"><a class="cybersport-matches__matches-match-wrap" href="/1"></a></div>""", live).size)
        assertEquals(emptyList<TournamentMatch>(), MatchesParser.parse(""))
    }

    /** The list on the screen knows the matches by their addresses and falls on two the same. */
    @Test
    fun `a match that is on the page twice is in the list once`() {
        assertEquals(listOf("https://dota2.ru/esport/dota2/match/1/", "https://dota2.ru/esport/dota2/match/2/"), parse(live, upcoming, live).map { it.url })
    }
}
