package n7.ad2.tournaments.domain.internal

import n7.ad2.tournaments.domain.model.MatchStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * While a match is being played dota2.ru gives a short `matchData`: no teams, no tournament, only the games.
 * The page of such a match still opens: the teams are taken from the games and the rest from the markup.
 */
class LiveMatchParserTest {

    private fun player(nick: String, teamId: Int, isRadiant: Int) =
        """{"player":{"player_nick":"$nick","player_team_id":$teamId},"hero":{"name":"Kez"},"kills":2,"deaths":1,"assists":3,"isRadiant":$isRadiant}"""

    private fun game(number: Int, stage: String, winner: Int) = """{"gameNumber":$number,"stage":"$stage","winner":$winner,"duration":1230,"dateStart":1797013682,
        "radiant":{"id":7132,"logo":17,"title":"DO KONCA","rating":1028,"position":34},
        "dire":{"id":25,"logo":18,"title":"Natus Vincere","rating":1500,"position":7},
        "scoreRadiant":15,"scoreDire":13,
        "players":[${player("Kiritych", 7132, 1)},${player("gotthejuice", 25, 0)}],"draft":[]}"""

    private fun page(games: String) = """<html><body>
        <div class="matches__slide js-item"><a class="matches__slide-dota" href="/t/"><img src="/img/esport/tournament_mini/1211.webp?5" alt="DreamLeague Season 30"></a>
        <a class="matches__slide__tournament-wrap" href="/t/" data-match="896308">DreamLeague Season 30</a></div>
        <h1 class="title-global">Матч Natus Vincere vs DO KONCA <small>DreamLeague Season 30</small></h1>
        <div class="esport-match-view-stream-player js-esport-match-view-stream-player"> PGlmcmFtZSBzcmM9Ii8vcGxheWVyLnR3aXRjaC50di8/cGFyZW50PWRvdGEyLnJ1JmNoYW5uZWw9ZG90YTJfcGFyYWdvbl9ydSYhYXV0b3BsYXkiIGZyYW1lYm9yZGVyPSIwIj48L2lmcmFtZT4= </div>
        <script>window.matchData = {"match":{"matchId":896308,"matchBO":3,"stage":"live","activeMap":2,"maps":[$games]},"user":{}};</script>
        </body></html>"""

    private val details by lazy { MatchDetailsParser.parse("url", page(game(1, "finished", 25) + "," + game(2, "live", 0)), nowSeconds = 1797016000) }

    @Test
    fun `a live match opens - the teams stand as the title of the page names them`() {
        assertEquals("Natus Vincere", details.left.name)
        assertEquals("DO KONCA", details.right.name)
        assertEquals(MatchStatus.LIVE, details.status)
        assertEquals(3, details.bestOf)
    }

    @Test
    fun `the score of a live match is the games already won`() {
        assertEquals(1, details.scoreLeft)
        assertEquals(0, details.scoreRight)
    }

    @Test
    fun `a match that is over may come short too`() {
        val games = game(1, "finished", 25) + "," + game(2, "finished", 7132) + "," + game(3, "finished", 7132)
        val over = MatchDetailsParser.parse("url", page(games).replace("\"matchBO\":3,\"stage\":\"live\"", "\"matchBO\":3,\"stage\":\"finished\""), nowSeconds = 1797016000)
        assertEquals(listOf(MatchStatus.FINISHED, 1, 2), listOf(over.status, over.scoreLeft, over.scoreRight))
    }

    @Test
    fun `the tournament of a live match is read from the page`() {
        assertEquals("DreamLeague Season 30", details.tournament)
        assertEquals("https://dota2.ru/img/esport/tournament_mini/1211.webp?5", details.tournamentLogoUrl)
    }

    @Test
    fun `the lineups of a live match are the players of its games`() {
        assertEquals(listOf("gotthejuice"), details.left.players.map { it.nick })
        assertEquals(listOf("Kiritych"), details.right.players.map { it.nick })
    }

    @Test
    fun `the kills of a game go to the team they belong to`() {
        assertEquals(13, details.maps[0].killsLeft)
        assertEquals(15, details.maps[0].killsRight)
        assertEquals(1797013682, details.startSeconds)
    }

    @Test
    fun `the broadcast of a live match is the player embedded in the page`() {
        assertEquals("dota2_paragon_ru", details.twitchChannel)
        assertEquals("https://player.twitch.tv/?parent=dota2.ru&channel=dota2_paragon_ru&!autoplay", details.streamUrl)
    }
}
