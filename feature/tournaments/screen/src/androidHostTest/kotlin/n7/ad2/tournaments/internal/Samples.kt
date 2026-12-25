package n7.ad2.tournaments.internal

import n7.ad2.tournaments.domain.model.DetailsTeam
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.MatchTeam
import n7.ad2.tournaments.domain.model.TournamentMatch

internal fun match(id: Int, status: MatchStatus = MatchStatus.UPCOMING) =
    TournamentMatch("https://dota2.ru/match/$id", "DreamLeague", "", MatchTeam("Team $id", ""), MatchTeam("Other", ""), status, null, null, null)

internal fun details(status: MatchStatus = MatchStatus.LIVE, scoreLeft: Int = 0, twitchChannel: String? = null, streamUrl: String? = null, technicalScore: String? = null) = MatchDetails(
    url = "url", tournament = "DreamLeague", tournamentLogoUrl = "", prize = null, stage = null, startSeconds = 0, bestOf = 3, status = status,
    left = DetailsTeam("Spirit", "", null, null, emptyList()), right = DetailsTeam("Tundra", "", null, null, emptyList()),
    scoreLeft = scoreLeft, scoreRight = 0, maps = emptyList(), headToHead = emptyList(), forecast = null, twitchChannel = twitchChannel, streamUrl = streamUrl, technicalScore = technicalScore,
)
