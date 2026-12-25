package n7.ad2.tournaments.domain.model

enum class MatchStatus { LIVE, UPCOMING, FINISHED }

data class MatchTeam(val name: String, val logoUrl: String)

data class TournamentMatch(
    val url: String,
    val tournament: String,
    val tournamentLogoUrl: String,
    val team1: MatchTeam,
    val team2: MatchTeam,
    val status: MatchStatus,
    /** "2:0" for finished matches, null otherwise. */
    val score: String?,
    /** Start time of an upcoming match in Moscow ("13:50 30.10"), "2 час. назад" for a finished one, game number and duration for a live one. */
    val time: String?,
    /** When an upcoming match begins, null when the site gave no time and for the other matches. */
    val startSeconds: Long?,
)
