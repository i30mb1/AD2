package n7.ad2.tournaments.domain.internal

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import kotlin.time.Clock
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.MatchTeam
import n7.ad2.tournaments.domain.model.TournamentMatch

/** Parses https://dota2.ru/esport/matches/ (live, upcoming and finished matches in one list). */
internal object MatchesParser {

    private const val BASE_URL = "https://dota2.ru"

    /** "13:50 30.10" */
    private val timeRegex = Regex("""(\d{1,2}):(\d{2})\s+(\d{1,2})\.(\d{1,2})""")

    /** A match is in the list once, the screen tells them apart by their addresses. */
    fun parse(html: String, nowSeconds: Long = Clock.System.now().epochSeconds): List<TournamentMatch> =
        Ksoup.parse(html).select("div.list-match-item").mapNotNull { parseMatch(it, nowSeconds) }.distinctBy { it.url }

    private fun parseMatch(item: Element, nowSeconds: Long): TournamentMatch? {
        val link = item.selectFirst("a.cybersport-matches__matches-match-wrap") ?: return null
        val left = link.selectFirst(".cybersport-matches__matches-block-left") ?: return null
        val right = link.selectFirst(".cybersport-matches__matches-block-right") ?: return null
        val tournamentLogo = item.selectFirst("a.cybersport-matches__matches-left img")
        val timeBlock = link.selectFirst(".cybersport-matches__matches-time")

        val status: MatchStatus
        var score: String? = null
        var time: String? = null
        when {
            timeBlock?.selectFirst(".live") != null -> {
                status = MatchStatus.LIVE
                time = timeBlock.selectFirst(".live")?.select("span")?.joinToString(" · ") { it.text().trim() }?.takeIf { it.isNotBlank() }
            }

            timeBlock?.selectFirst(".score") != null -> {
                status = MatchStatus.FINISHED
                score = timeBlock.selectFirst(".score")?.text()?.trim()
                time = item.selectFirst(".time_block_mobile span")?.text()?.trim()?.takeIf { it.isNotBlank() }
            }

            else -> {
                status = MatchStatus.UPCOMING
                time = timeBlock?.selectFirst(".time")?.text()?.trim()?.takeIf { it.isNotBlank() }
            }
        }

        return TournamentMatch(
            url = absolute(link.attr("href")),
            tournament = tournamentLogo?.attr("data-title-tooltipe").orEmpty(),
            tournamentLogoUrl = absolute(tournamentLogo?.attr("src").orEmpty()),
            team1 = parseTeam(left),
            team2 = parseTeam(right),
            status = status,
            score = score,
            time = time,
            startSeconds = time?.takeIf { status == MatchStatus.UPCOMING }?.let { startOf(it, nowSeconds) },
        )
    }

    private fun startOf(time: String, nowSeconds: Long): Long? {
        val (hour, minute, day, month) = timeRegex.matchEntire(time)?.destructured ?: return null
        return siteTime(day.toInt(), month.toInt(), hour.toInt(), minute.toInt(), nowSeconds)
    }

    private fun parseTeam(block: Element) = MatchTeam(
        name = block.selectFirst(".cybersport-matches__matches-name")?.text().orEmpty().trim(),
        logoUrl = absolute(block.selectFirst("img.cybersport-matches__matches-team")?.attr("src").orEmpty()),
    )

    private fun absolute(path: String): String = when {
        path.isBlank() -> ""
        path.startsWith("http") -> path
        else -> BASE_URL + path
    }
}
