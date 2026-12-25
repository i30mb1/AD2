package n7.ad2.tournaments.domain.internal

import n7.ad2.tournaments.domain.model.DetailsPlayer
import n7.ad2.tournaments.domain.model.MatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Until a match begins, and when it was never played, its page has no `matchData`: everything is in the markup. */
class MarkupMatchParserTest {

    private fun page(date: String, score: String) = """<html><body>
        <div data-match="896420" class="matches__slide js-item"><a class="matches__slide-dota" href="/t/"><img src="/img/esport/tournament_mini/72570.webp?17" alt="t"></a></div>
        <h1 class="title-global" style="text-align: center;"> Матч Team Lynx vs Pandilo Brothers <small>Esports Pro Circuit Season 5</small> </h1>
        <div class="cybersport-matches-match__preview">
        <div class="cybersport-matches-match__preview-descr">
          <a class="cybersport-matches-match__preview-descr-name" href="/t/"> Esports Pro Circuit Season 5 </a>
          <div class="cybersport-matches-match__preview-descr-text"> </div>
          <div class="cybersport-matches-match__preview-descr-text"> $date </div>
        </div>
        <div class="cybersport-matches-match__preview-teams">
          <div class="cybersport-matches-match__preview-teams-team">
            <a href="/esport/dota2/team/6733-team-lynx/" class="cybersport-matches-match__preview-teams-img"><img src="/img/esport/team/6733.webp?1" alt="img"></a>
            <ul class="cybersport-matches-match__preview-teams-list">
              <li class="cybersport-matches-match__preview-teams-item"><img src="/img/flags/ua.png" alt="img"><a href="/esport/dota2/team/6733-team-lynx/"> Team Lynx </a></li>
              <li class="cybersport-matches-match__preview-teams-item"><img src="/img/flags/kz.png" alt="img" title="Казахстан"><a href="/esport/dota2/player/5449-v1olent/"> v1olent` </a></li>
              <li class="cybersport-matches-match__preview-teams-item"><img src="/img/flags/ua.png" alt="img"><a href="/esport/dota2/player/6654-kreker/"> kreker </a><img src="/img/esport/captain.png" title="Капитан" alt=""></li>
            </ul>
          </div>
          <div class="cybersport-matches-match__preview-teams-score"><a href="#"> $score </a> Best of 3 </div>
          <div class="cybersport-matches-match__preview-teams-team cybersport-matches-match__preview-teams-team--right">
            <a href="/esport/dota2/team/142475-pandilo-brothers/" class="cybersport-matches-match__preview-teams-img"><img src="/img/esport/team/142475.webp?2" alt="img"></a>
            <ul class="cybersport-matches-match__preview-teams-list">
              <li class="cybersport-matches-match__preview-teams-item"><a href="/esport/dota2/team/142475-pandilo-brothers/"> Pandilo Brothers </a><img src="/img/flags/pe.png" alt="img"></li>
              <li class="cybersport-matches-match__preview-teams-item"><a href="/esport/dota2/player/1187-costabile/"> Costabile </a></li>
            </ul>
          </div>
        </div></div></body></html>"""

    private fun parse(date: String = "25 Декабря 18:00", score: String = "VS") =
        MatchDetailsParser.parse("https://dota2.ru/esport/dota2/match/896420-team-lynx-vs-pandilo-brothers/", page(date, score), nowSeconds = 1_798_208_880)

    @Test
    fun `a match that has not begun opens`() {
        val match = parse()
        assertEquals(listOf(MatchStatus.UPCOMING, 1_798_210_800L, 3, null), listOf(match.status, match.startSeconds, match.bestOf, match.technicalScore))
        assertEquals("Esports Pro Circuit Season 5", match.tournament)
        assertEquals("https://dota2.ru/img/esport/tournament_mini/72570.webp?17", match.tournamentLogoUrl)
        assertEquals(listOf("Team Lynx", "https://dota2.ru/img/esport/team/6733.webp?1"), listOf(match.left.name, match.left.logoUrl))
        assertEquals(listOf("Pandilo Brothers", "https://dota2.ru/img/esport/team/142475.webp?2"), listOf(match.right.name, match.right.logoUrl))
        assertEquals(
            listOf(DetailsPlayer("v1olent`", "https://dota2.ru/img/flags/kz.png", null, false, null), DetailsPlayer("kreker", "https://dota2.ru/img/flags/ua.png", null, true, null)),
            match.left.players,
        )
        assertEquals(listOf(DetailsPlayer("Costabile", null, null, false, null)), match.right.players)
    }

    @Test
    fun `a match that was not played has the result of the site instead of a score`() {
        val match = parse("Завершен / 23 Декабря 19:00", """<div class="match-shop-result"> П:ТЛ </div>""")
        assertEquals(listOf(MatchStatus.FINISHED, "П:ТЛ", 1_798_041_600L), listOf(match.status, match.technicalScore, match.startSeconds))
    }

    @Test
    fun `a score of numbers is a score`() {
        val match = parse("Завершен / 23 Декабря 19:00", "2 : 1")
        assertEquals(listOf(MatchStatus.FINISHED, 2, 1, null), listOf(match.status, match.scoreLeft, match.scoreRight, match.technicalScore))
    }

    @Test
    fun `a match whose time is not known opens without it`() = assertEquals(0L, parse("Скоро").startSeconds)

    @Test
    fun `a page of something else is a failure`() {
        assertThrows(IllegalStateException::class.java) { MatchDetailsParser.parse("url", "<html><body>404</body></html>") }
    }
}
