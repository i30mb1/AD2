package n7.ad2.tournaments.domain.internal

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import n7.ad2.tournaments.domain.model.DetailsPlayer
import n7.ad2.tournaments.domain.model.DetailsTeam
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus

/** The page of a match that has not begun or was never played: the teams with their players and the time, all of it only in the markup. */
internal object MatchMarkupParser {

    private const val BASE_URL = "https://dota2.ru"
    private const val PREVIEW = "cybersport-matches-match__preview"
    private val months = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")

    /** "25 Декабря 18:00" */
    private val dateRegex = Regex("""(\d{1,2})\s+(\p{L}+)\s+(\d{1,2}):(\d{2})""")
    private val bestOfRegex = Regex("""Best of (\d{1,2})""")
    private val scoreRegex = Regex("""(\d{1,2})\s*:\s*(\d{1,2})""")
    private val idRegex = Regex("""/match/(\d+)""")

    fun parse(url: String, html: String, nowSeconds: Long): MatchDetails {
        val page = Ksoup.parse(html)
        val (left, right) = page.select(".$PREVIEW-teams-team").takeIf { it.size == 2 } ?: error("no match data on the page")
        val about = page.select(".$PREVIEW-descr-text").map { it.text().trim() }
        val scoreBlock = page.selectFirst(".$PREVIEW-teams-score")
        val result = scoreBlock?.selectFirst("a")?.text().orEmpty().trim()
        val score = scoreRegex.matchEntire(result)?.groupValues
        val isFinished = about.any { it.startsWith("Завершен") }
        val id = idRegex.find(url)?.groupValues?.get(1)
        return MatchDetails(
            url = url,
            tournament = page.selectFirst(".$PREVIEW-descr-name")?.text().orEmpty().trim(),
            tournamentLogoUrl = id?.let { page.selectFirst(".matches__slide[data-match=$it] a.matches__slide-dota img") }.address().orEmpty(),
            prize = null,
            stage = null,
            startSeconds = about.firstNotNullOfOrNull { startOf(it, nowSeconds) } ?: 0,
            bestOf = bestOfRegex.find(scoreBlock?.text().orEmpty())?.groupValues?.get(1)?.toInt() ?: 0,
            status = if (isFinished) MatchStatus.FINISHED else MatchStatus.UPCOMING,
            left = parseTeam(left),
            right = parseTeam(right),
            scoreLeft = score?.get(1)?.toInt() ?: 0,
            scoreRight = score?.get(2)?.toInt() ?: 0,
            maps = emptyList(),
            headToHead = emptyList(),
            forecast = null,
            twitchChannel = null,
            streamUrl = null,
            technicalScore = result.takeIf { isFinished && score == null && it.isNotEmpty() },
        )
    }

    private fun startOf(text: String, nowSeconds: Long): Long? {
        val (day, month, hour, minute) = dateRegex.find(text)?.destructured ?: return null
        // an unknown month is the 0th, there is no such day
        return siteTime(day.toInt(), months.indexOf(month.lowercase()) + 1, hour.toInt(), minute.toInt(), nowSeconds)
    }

    /** The first line of the list is the team itself. */
    private fun parseTeam(team: Element) = DetailsTeam(
        name = team.selectFirst("a[href*=/team/]:not(.$PREVIEW-teams-img)")?.text().orEmpty().trim(),
        logoUrl = team.selectFirst(".$PREVIEW-teams-img img").address().orEmpty(),
        rating = null,
        position = null,
        players = team.select(".$PREVIEW-teams-item").mapNotNull(::parsePlayer),
    )

    private fun parsePlayer(item: Element): DetailsPlayer? {
        val nick = item.selectFirst("a[href*=/player/]")?.text()?.trim() ?: return null
        return DetailsPlayer(
            nick = nick,
            flagUrl = item.selectFirst("img[src*=/flags/]").address(),
            leaderboard = null,
            isCaptain = item.selectFirst("img[src*=captain]") != null,
            kda = null,
        )
    }

    private fun Element?.address(): String? = this?.attr("src")?.takeIf { it.isNotEmpty() }?.let { if (it.startsWith("http")) it else BASE_URL + it }
}
