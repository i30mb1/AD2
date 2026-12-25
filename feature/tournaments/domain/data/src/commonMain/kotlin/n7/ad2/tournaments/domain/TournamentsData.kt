package n7.ad2.tournaments.domain

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import n7.ad2.tournaments.domain.internal.MatchDetailsParser
import n7.ad2.tournaments.domain.internal.MatchesParser
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.TournamentMatch

/**
 * The matches of the site dota2.ru, read from its pages.
 *
 * @param httpGet the text behind an address, it fails when there is none; it has to introduce itself as [USER_AGENT]
 */
class TournamentsData(private val httpGet: suspend (url: String) -> String, private val io: CoroutineDispatcher) {

    suspend fun loadMatches(): List<TournamentMatch> = withContext(io) { MatchesParser.parse(httpGet(MATCHES_URL)) }

    /** How many matches are being played right now. */
    suspend fun countLiveMatches(): Int = loadMatches().count { match -> match.status == MatchStatus.LIVE }

    /** @param url of a match from the list */
    suspend fun loadMatch(url: String): MatchDetails = withContext(io) { MatchDetailsParser.parse(url, httpGet(url)) }

    companion object {
        const val MATCHES_URL = "https://dota2.ru/esport/matches/"

        /** Desktop on purpose: the site serves a different markup to mobile browsers and the parsers are written for the desktop one. */
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    }
}
