package n7.ad2.tournaments.domain.internal

import n7.ad2.tournaments.domain.model.DetailsPlayer
import n7.ad2.tournaments.domain.model.DetailsTeam
import n7.ad2.tournaments.domain.model.DraftHero
import n7.ad2.tournaments.domain.model.Forecast
import n7.ad2.tournaments.domain.model.GameMap
import n7.ad2.tournaments.domain.model.MapPlayer
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.PastMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** The page of a match with all its data. The site writes some numbers as texts and an empty object as an empty list. */
class FullMatchParserTest {

    private val left = """"id":"7","logo":17,"title":"Team \"Spirit\" {"""
    private val right = """"id":8,"logo":null,"title":"Tundra""""

    private fun page(more: String = "") = """<html><script>window.matchData = {"match":{"matchId":1,"matchBO":"3","grid":"1/4 финала","dateStart":1790000000,"dateEnd":0,
        "radiant":{$left","rating":1512,"position":"3","players":[{"id":5,"nickname":"Yatoro","status":0,"leaderboard":2,"flag":{"abbr":"ua"}},{"id":6,"nickname":"Miposhka","status":1,"flag":[]}]},
        "dire":{$right,"rating":null,"players":[]},
        "players":{"5":{"stats":{"kda":"7.125"}},"6":{"stats":[]}},
        "tournament":{"tournament_id":1237,"tournament_title":"CIS Battle 5","tournament_logo_mini":18,"tournament_prize":1000000},
        "radiantTeamScore":"1","direTeamScore":0,
        "lastGames":{"togetherGames":{"matches":[{"dateStart":1780000000,"tournament":{"tournament_title":"DreamLeague"},"radiant":{$right},"dire":{$left"},"scoreRadiant":2,"scoreDire":1},null]}},
        "forecast":{"showForecast":true,"teamLeft":{"proc":55},"teamRight":{"proc":40},"draw":{"proc":5}},
        "maps":[{"gameNumber":2,"stage":"live","winner":0,"radiant":{$left"},"dire":{$right}},
            {"gameNumber":1,"stage":"finished","winner":7,"duration":1230.9,"radiant":{$right},"dire":{$left"},"scoreRadiant":15,"scoreDire":32,
            "draft":[{"teamId":7,"isPick":1,"hero":{"name":"Nature's Prophet"}},{"teamId":8,"isPick":0,"hero":{"name":"Kez"}},{"teamId":8,"hero":[]}],
            "players":[{"player":{"player_nick":"Yatoro"},"hero":{"name":"Kez"},"level":25,"kills":12,"deaths":3,"assists":24,"gpm":512,"xpm":1204,"netWorth":20000,"isRadiant":0,
                "items":{"items":[{"item_image_source":"/img/items/bfury.webp"},{"item_image_source":null},[]]}},{"hero":null}]}]
        $more},"user":{}};</script></html>"""

    private fun parse(page: String = page(), nowSeconds: Long = 1790000100) = MatchDetailsParser.parse("url", page, nowSeconds)

    @Test
    fun `a match has its tournament, its stage and its score`() {
        val details = parse()
        assertEquals("CIS Battle 5", details.tournament)
        assertEquals("https://dota2.ru/img/esport/tournament_mini/1237.webp?18", details.tournamentLogoUrl)
        assertEquals("1000000", details.prize)
        assertEquals("1/4 финала", details.stage)
        assertEquals(listOf<Any>(3, 1, 0, 1790000000L), listOf<Any>(details.bestOf, details.scoreLeft, details.scoreRight, details.startSeconds))
        assertEquals(Forecast(55, 5, 40), details.forecast)
    }

    @Test
    fun `a team has its players, their countries and how they play`() {
        assertEquals(
            DetailsTeam(
                name = "Team \"Spirit\" {",
                logoUrl = "https://dota2.ru/img/esport/team/7.webp?17",
                rating = 1512,
                position = 3,
                players = listOf(DetailsPlayer("Yatoro", "https://dota2.ru/img/flags/ua.png", 2, false, 7.125), DetailsPlayer("Miposhka", null, null, true, null)),
            ),
            parse().left,
        )
        assertEquals(DetailsTeam("Tundra", "https://dota2.ru/img/esport/team/8.webp?0", null, null, emptyList()), parse().right)
    }

    @Test
    fun `the games are in their order, what is done in them belongs to the teams and not to the sides`() {
        assertEquals(
            listOf(
                GameMap(
                    number = 1, isFinished = true, winnerIsLeft = true, durationSeconds = 1230, killsLeft = 32, killsRight = 15,
                    draft = listOf(
                        DraftHero("Nature's Prophet", "file:///android_asset/heroes/nature's_prophet/full.webp", isPick = true, isLeft = true),
                        DraftHero("Kez", "file:///android_asset/heroes/kez/full.webp", isPick = false, isLeft = false),
                    ),
                    players = listOf(
                        MapPlayer("Yatoro", "Kez", "file:///android_asset/heroes/kez/full.webp", 25, 12, 3, 24, 512, 1204, 20000, listOf("https://dota2.ru/img/items/bfury.webp"), isLeft = true),
                    ),
                ),
                GameMap(2, isFinished = false, winnerIsLeft = null, 0, 0, 0, emptyList(), emptyList()),
            ),
            parse().maps,
        )
    }

    @Test
    fun `the matches the teams have played before`() {
        assertEquals(
            listOf(PastMatch(1780000000, "DreamLeague", "Tundra", "https://dota2.ru/img/esport/team/8.webp?0", "Team \"Spirit\" {", "https://dota2.ru/img/esport/team/7.webp?17", 2, 1)),
            parse().headToHead,
        )
    }

    @Test
    fun `a match is upcoming until its start and is over when it has an end`() {
        val withoutGames = page().replace("\"maps\"", "\"old\"")
        assertEquals(MatchStatus.UPCOMING, parse(withoutGames, nowSeconds = 1789999999).status)
        assertEquals(MatchStatus.LIVE, parse(withoutGames, nowSeconds = 1790000000).status)
        assertEquals(MatchStatus.LIVE, parse(nowSeconds = 1789999999).status)
        assertEquals(MatchStatus.FINISHED, parse(page(""","stage":"finished"""")).status)
        assertEquals(MatchStatus.FINISHED, parse(page().replace("\"dateEnd\":0", "\"dateEnd\":1790000001")).status)
    }

    @Test
    fun `the broadcast on Twitch is better than another one`() {
        val details = parse(page(""","streams":[{"service":"kick","link":"https://kick.com/a"},{"service":"twitch","serviceId":"dota2ti","link":"https://twitch.tv/dota2ti"}]"""))
        assertEquals("dota2ti", details.twitchChannel)
        assertEquals("https://twitch.tv/dota2ti", details.streamUrl)

        val other = parse(page(""","streams":[{"service":"kick","link":"https://kick.com/a"}]"""))
        assertNull(other.twitchChannel)
        assertEquals("https://kick.com/a", other.streamUrl)
    }

    /** The phone falls when it is asked to open such an address. */
    @Test
    fun `a broadcast that is not a page of the internet is not offered`() {
        fun link(address: String) = parse(page(""","streams":[{"service":"other","link":"$address"}]""")).streamUrl
        assertNull(link("file:///data/a"))
        assertNull(link("a"))
        assertEquals("https://player.vk.com/a", link("//player.vk.com/a"))
    }

    @Test
    fun `what can not be a channel of Twitch is opened by its link`() {
        val details = parse(page(""","streams":[{"service":"twitch","serviceId":"a b/..","link":"https://twitch.tv/a"}]"""))
        assertNull(details.twitchChannel)
        assertEquals("https://twitch.tv/a", details.streamUrl)
    }

    @Test
    fun `a series can not be endless`() {
        assertEquals(99, parse(page().replace("\"matchBO\":\"3\"", "\"matchBO\":2000000000")).bestOf)
    }

    @Test
    fun `a page without a match says so`() {
        fun reason(html: String) = assertThrows(IllegalStateException::class.java) { parse(html) }.message
        assertEquals("no match data on the page", reason("<html></html>"))
        assertEquals("match data is cut off", reason("window.matchData = {\"match\":{"))
        assertEquals("no match in the match data", reason("window.matchData = {\"match\":[]}"))
        assertEquals("no teams in the match data", reason("window.matchData = {\"match\":{\"maps\":[]}}"))
    }
}
