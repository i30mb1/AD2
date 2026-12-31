package n7.ad2.companion.internal.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The site that knows the matches of the players. It leaves turbo, events and ability draft out of every number by itself ("significant" of its API).
 *
 * @param load the text behind an address, it fails when there is none
 */
internal class OpenDota(private val load: suspend (url: String) -> String) {

    private val json = Json { ignoreUnknownKeys = true }

    /** Four small requests one after another: the agreement may be taken back between them. */
    suspend fun profile(number: String): Profile {
        val player = json.decodeFromString<PlayerAnswer>(ask(number))
        val results = json.decodeFromString<ResultsAnswer>(ask("$number/wl"))
        val matches = json.decodeFromString<List<MatchAnswer>>(ask("$number/matches?limit=$MATCHES"))
        val heroes = json.decodeFromString<List<HeroAnswer>>(ask("$number/heroes"))
        return Profile(
            rank = player.rank,
            place = player.place,
            wins = results.wins,
            losses = results.losses,
            matches = matches.mapNotNull(MatchAnswer::toMatch),
            heroes = heroes.filter { it.games > 0 }.sortedByDescending { it.games }.take(HEROES).map { ProfileHero(it.id, it.games, it.wins) },
        )
    }

    private suspend fun ask(path: String): String {
        currentCoroutineContext().ensureActive()
        return load("https://api.opendota.com/api/players/$path")
    }

    private companion object {
        const val MATCHES = 20
        const val HEROES = 5
    }
}

@Serializable
private class PlayerAnswer(@SerialName("rank_tier") val rank: Int? = null, @SerialName("leaderboard_rank") val place: Int? = null)

@Serializable
private class ResultsAnswer(@SerialName("win") val wins: Int, @SerialName("lose") val losses: Int)

@Serializable
private class HeroAnswer(@SerialName("hero_id") val id: Int, val games: Int, @SerialName("win") val wins: Int)

@Serializable
private class MatchAnswer(
    @SerialName("match_id") val id: Long,
    @SerialName("player_slot") val slot: Int,
    @SerialName("radiant_win") val isRadiantWin: Boolean? = null,
    @SerialName("hero_id") val hero: Int,
    @SerialName("start_time") val startedAt: Long,
    @SerialName("duration") val seconds: Int,
    val kills: Int? = null,
    val deaths: Int? = null,
    val assists: Int? = null,
) {
    /** null when nobody knows who has won or how the player did. */
    fun toMatch(): ProfileMatch? {
        if (isRadiantWin == null || kills == null || deaths == null || assists == null) return null
        return ProfileMatch(id, hero, isWin = isRadiantWin == slot < DIRE, kills, deaths, assists, seconds, startedAt * 1000)
    }
}

/** The places of Dire start here. */
private const val DIRE = 128
