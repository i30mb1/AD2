package n7.ad2.tournaments.domain.internal

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import n7.ad2.tournaments.domain.model.DetailsPlayer
import n7.ad2.tournaments.domain.model.DetailsTeam
import n7.ad2.tournaments.domain.model.DraftHero
import n7.ad2.tournaments.domain.model.Forecast
import n7.ad2.tournaments.domain.model.GameMap
import n7.ad2.tournaments.domain.model.MapPlayer
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.PastMatch

/**
 * The match page of dota2.ru embeds all its data as `window.matchData = {...}`; reading it is much more
 * stable than reading the markup. A match that has not begun has no such data, its page is read by [MatchMarkupParser].
 */
internal object MatchDetailsParser {

    private const val BASE_URL = "https://dota2.ru"

    /** The page draws a mark for each game of the series. */
    private const val MOST_GAMES = 99
    private const val MARKER = "window.matchData = "
    private val base64 = Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)
    private val twitchNameRegex = Regex("[A-Za-z0-9_]+")
    private val twitchChannelRegex = Regex("""twitch\.tv/.*[?&]channel=([A-Za-z0-9_]+)""")

    fun parse(url: String, html: String, nowSeconds: Long = Clock.System.now().epochSeconds): MatchDetails {
        if (MARKER !in html) return MatchMarkupParser.parse(url, html, nowSeconds)
        val match = Json.parseToJsonElement(extractJson(html)).jsonObject.obj("match") ?: error("no match in the match data")
        return parseJson(url, match, html, nowSeconds)
    }

    /** Cuts the object literal out of the page: braces are matched with strings and escapes taken into account. */
    fun extractJson(html: String): String {
        val start = html.indexOf(MARKER).takeIf { it >= 0 }?.plus(MARKER.length) ?: error("no match data on the page")
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until html.length) {
            val c = html[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return html.substring(start, i + 1)
                    }
                }
            }
        }
        error("match data is cut off")
    }

    /**
     * A match that is being played, and lately one that is over too, comes short: `radiant`, `dire`, `tournament` and the score are missing, only the
     * games are there. Then the teams are taken from the first game, their order and the tournament from the markup.
     */
    private fun parseJson(url: String, match: JsonObject, html: String, nowSeconds: Long): MatchDetails {
        val matchRadiant = match.obj("radiant")
        val matchDire = match.obj("dire")
        val isShort = matchRadiant == null || matchDire == null
        val page = if (isShort) Ksoup.parse(html) else null
        val firstGame = match.list("maps").minByOrNull { it.int("gameNumber") }
        val (radiant, dire) = if (isShort) {
            val one = firstGame?.obj("radiant") ?: error("no teams in the match data")
            val two = firstGame.obj("dire") ?: error("no teams in the match data")
            // the site lists the teams in the order of the title, the side in the game says nothing about it
            val title = page?.selectFirst("h1.title-global")?.text().orEmpty()
            val oneAt = title.indexOf(one.str("title").orEmpty())
            val twoAt = title.indexOf(two.str("title").orEmpty())
            val isSwapped = twoAt >= 0 && (oneAt < 0 || twoAt < oneAt)
            if (isSwapped) two to one else one to two
        } else {
            matchRadiant to matchDire
        }
        val leftId = radiant.int("id")
        val tournament = match.obj("tournament")
        val streams = match.list("streams")
        val twitch = streams.firstOrNull { it.str("service") == "twitch" }
        val maps = match.list("maps").map { parseMap(it, leftId) }.sortedBy { it.number }
        val start = match.long("dateStart").takeIf { it > 0 } ?: firstGame?.long("dateStart") ?: 0
        val embedded = page?.let(::embeddedPlayer)
        val slide = page?.selectFirst("a.matches__slide__tournament-wrap[data-match=${match.int("matchId")}]")
        val status = when {
            match.long("dateEnd") > 0 || match.str("stage") == "finished" -> MatchStatus.FINISHED
            maps.isNotEmpty() || start <= nowSeconds -> MatchStatus.LIVE
            else -> MatchStatus.UPCOMING
        }
        return MatchDetails(
            url = url,
            tournament = tournament?.str("tournament_title") ?: page?.selectFirst("h1.title-global small")?.text().orEmpty(),
            tournamentLogoUrl = tournament?.let { "$BASE_URL/img/esport/tournament_mini/${it.int("tournament_id")}.webp?${it.long("tournament_logo_mini")}" }
                ?: slide?.parent()?.selectFirst("a.matches__slide-dota img")?.attr("src")?.takeIf { it.isNotEmpty() }?.let { BASE_URL + it }.orEmpty(),
            prize = tournament?.str("tournament_prize"),
            stage = match.str("grid"),
            startSeconds = start,
            bestOf = match.int("matchBO").coerceIn(0, MOST_GAMES),
            status = status,
            left = parseTeam(radiant, match.obj("players"), firstGame),
            right = parseTeam(dire, match.obj("players"), firstGame),
            scoreLeft = if (isShort) maps.count { it.winnerIsLeft == true } else match.int("radiantTeamScore"),
            scoreRight = if (isShort) maps.count { it.winnerIsLeft == false } else match.int("direTeamScore"),
            maps = maps,
            headToHead = match.obj("lastGames")?.obj("togetherGames")?.list("matches").orEmpty().map(::parsePast),
            forecast = parseForecast(match.obj("forecast")),
            twitchChannel = twitch?.str("serviceId")?.takeIf(twitchNameRegex::matches) ?: embedded?.let { twitchChannelRegex.find(it)?.groupValues?.get(1) },
            streamUrl = (twitch ?: streams.firstOrNull())?.str("link")?.let(::webAddress) ?: embedded,
        )
    }

    /** A team without its own list of players (a match being played) gets the players of [game]. */
    private fun parseTeam(team: JsonObject, playerStats: JsonObject?, game: JsonObject?): DetailsTeam {
        val listed = team.list("players").map { player ->
            DetailsPlayer(
                nick = player.str("nickname").orEmpty(),
                flagUrl = player.obj("flag")?.str("abbr")?.let { "$BASE_URL/img/flags/$it.png" },
                leaderboard = player.intOrNull("leaderboard"),
                isCaptain = player.int("status") == 1,
                kda = playerStats?.obj(player.int("id").toString())?.obj("stats")?.double("kda"),
            )
        }
        val playing = game?.list("players").orEmpty()
            .mapNotNull { it.obj("player") }
            .filter { it.int("player_team_id") == team.int("id") }
            .map { player ->
                DetailsPlayer(
                    nick = player.str("player_nick").orEmpty(),
                    flagUrl = player.obj("flag")?.str("abbr")?.let { "$BASE_URL/img/flags/$it.png" },
                    leaderboard = player.intOrNull("player_leaderboard"),
                    isCaptain = false,
                    kda = null,
                )
            }
        return DetailsTeam(
            name = team.str("title").orEmpty(),
            logoUrl = teamLogo(team),
            rating = team.intOrNull("rating"),
            position = team.intOrNull("position"),
            players = listed.ifEmpty { playing },
        )
    }

    private fun parseMap(map: JsonObject, leftId: Int): GameMap {
        val radiantId = map.obj("radiant")?.int("id")
        val leftIsRadiant = radiantId == leftId
        val winner = map.int("winner").takeIf { it != 0 }
        val isFinished = map.str("stage") == "finished"
        fun isLeftTeam(teamId: Int) = teamId == leftId
        val scoreRadiant = map.int("scoreRadiant")
        val scoreDire = map.int("scoreDire")
        return GameMap(
            number = map.int("gameNumber"),
            isFinished = isFinished,
            winnerIsLeft = if (isFinished && winner != null) isLeftTeam(winner) else null,
            durationSeconds = map.int("duration"),
            killsLeft = if (leftIsRadiant) scoreRadiant else scoreDire,
            killsRight = if (leftIsRadiant) scoreDire else scoreRadiant,
            draft = map.list("draft").mapNotNull { pick ->
                val hero = pick.obj("hero") ?: return@mapNotNull null
                DraftHero(hero.str("name").orEmpty(), heroIcon(hero), pick.int("isPick") == 1, isLeftTeam(pick.int("teamId")))
            },
            players = map.list("players").mapNotNull { player ->
                val hero = player.obj("hero") ?: return@mapNotNull null
                val isRadiant = player.int("isRadiant") == 1
                MapPlayer(
                    nick = player.obj("player")?.str("player_nick").orEmpty(),
                    heroName = hero.str("name").orEmpty(),
                    heroIconUrl = heroIcon(hero),
                    level = player.int("level"),
                    kills = player.int("kills"),
                    deaths = player.int("deaths"),
                    assists = player.int("assists"),
                    gpm = player.int("gpm"),
                    xpm = player.int("xpm"),
                    netWorth = player.int("netWorth"),
                    itemIconUrls = player.obj("items")?.list("items").orEmpty().mapNotNull { item ->
                        item.str("item_image_source")?.let { BASE_URL + it }
                    },
                    isLeft = isRadiant == leftIsRadiant,
                )
            },
        )
    }

    private fun parsePast(game: JsonObject): PastMatch {
        val radiant = game.obj("radiant")
        val dire = game.obj("dire")
        return PastMatch(
            startSeconds = game.long("dateStart"),
            tournament = game.obj("tournament")?.str("tournament_title").orEmpty(),
            leftName = radiant?.str("title").orEmpty(),
            leftLogoUrl = radiant?.let(::teamLogo).orEmpty(),
            rightName = dire?.str("title").orEmpty(),
            rightLogoUrl = dire?.let(::teamLogo).orEmpty(),
            scoreLeft = game.int("scoreRadiant"),
            scoreRight = game.int("scoreDire"),
        )
    }

    private fun parseForecast(forecast: JsonObject?): Forecast? {
        if (forecast == null || !forecast.isTrue("showForecast")) return null
        val left = forecast.obj("teamLeft")?.int("proc") ?: return null
        val right = forecast.obj("teamRight")?.int("proc") ?: return null
        val draw = forecast.obj("draw")?.int("proc") ?: 0
        return Forecast(left, draw, right).takeIf { left + right + draw > 0 }
    }

    /** The player of a live match is in the page as a base64 `<iframe>`; its address. */
    private fun embeddedPlayer(page: Document): String? {
        val encoded = page.selectFirst(".js-esport-match-view-stream-player")?.text()?.trim().orEmpty()
        if (encoded.isEmpty()) return null
        val iframe = runCatching { base64.decode(encoded).decodeToString() }.getOrNull() ?: return null
        val src = Ksoup.parse(iframe).selectFirst("iframe")?.attr("src").orEmpty()
        return webAddress(src)
    }

    /** Null when it is not a page of the internet: a phone falls when it is asked to open anything else. */
    private fun webAddress(address: String): String? = when {
        address.startsWith("//") -> "https:$address"
        address.startsWith("https://") || address.startsWith("http://") -> address
        else -> null
    }

    private fun teamLogo(team: JsonObject) = "$BASE_URL/img/esport/team/${team.int("id")}.webp?${team.long("logo")}"

    /** Same folder naming as the app's own hero assets: `heroes/<name lowercase, spaces as _>/full.webp`. */
    private fun heroIcon(hero: JsonObject) = "file:///android_asset/heroes/${hero.str("name").orEmpty().lowercase().replace(" ", "_")}/full.webp"
}
