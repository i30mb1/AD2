package n7.ad2.companion.internal.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertThrows
import org.junit.Test

/** The answers are real, of a professional whose number everybody knows, only shortened. */
internal class OpenDotaTest {

    private val asked = mutableListOf<String>()
    private val answers = mutableMapOf(
        "" to """{"profile":{"account_id":302214028,"personaname":"desert eagle","steamid":"76561198262479756","fh_unavailable":false},"rank_tier":80,"leaderboard_rank":4,"computed_mmr":null}""",
        "/wl" to """{"win":4600,"lose":3287}""",
        "/matches?limit=20" to """[
            {"match_id":9160060462,"player_slot":132,"radiant_win":true,"duration":2601,"game_mode":2,"lobby_type":1,"hero_id":129,"start_time":1797877825,"kills":9,"deaths":9,"assists":11,"leaver_status":0},
            {"match_id":9157522781,"player_slot":2,"radiant_win":false,"duration":2727,"game_mode":2,"lobby_type":1,"hero_id":60,"start_time":1797781767,"kills":21,"deaths":3,"assists":13,"leaver_status":0},
            {"match_id":9157352439,"player_slot":4,"radiant_win":true,"duration":2180,"game_mode":2,"lobby_type":1,"hero_id":19,"start_time":1797775000,"kills":1,"deaths":2,"assists":3,"leaver_status":0},
            {"match_id":9157352400,"player_slot":128,"radiant_win":false,"duration":2180,"game_mode":2,"lobby_type":1,"hero_id":19,"start_time":1797770000,"kills":1,"deaths":2,"assists":3,"leaver_status":0}]""",
        "/heroes" to """[
            {"hero_id":97,"last_played":1797517569,"games":754,"win":458,"with_games":200,"with_win":114},
            {"hero_id":2,"last_played":1787476452,"games":511,"win":304},{"hero_id":129,"last_played":1797877825,"games":509,"win":295},
            {"hero_id":7,"last_played":1797705710,"games":320,"win":192},{"hero_id":69,"last_played":1797521424,"games":259,"win":159},
            {"hero_id":96,"last_played":1787482181,"games":250,"win":140},{"hero_id":123,"last_played":0,"games":0,"win":0}]""",
    )
    private val openDota = OpenDota { url ->
        asked += url
        answers.getValue(url.removePrefix("https://api.opendota.com/api/players/302214028"))
    }

    @Test
    fun `four requests are the whole profile`() = runTest {
        val profile = openDota.profile("302214028")

        assertThat(asked).hasSize(4)
        assertThat(profile.rank).isEqualTo(80)
        assertThat(profile.place).isEqualTo(4)
        assertThat(profile.games).isEqualTo(7887)
        assertThat(profile.wins).isEqualTo(4600)
        // Radiant has the places below 128
        assertThat(profile.matches.map { it.isWin }).containsExactly(false, false, true, true).inOrder()
        assertThat(profile.matches.first()).isEqualTo(ProfileMatch(id = 9160060462, hero = 129, isWin = false, kills = 9, deaths = 9, assists = 11, seconds = 2601, startedAt = 1797877825000))
        assertThat(profile.heroes.map { it.id }).containsExactly(97, 2, 129, 7, 69).inOrder()
        assertThat(profile.heroes.first()).isEqualTo(ProfileHero(97, games = 754, wins = 458))
    }

    @Test
    fun `a hidden player has no matches, no rank and no heroes`() = runTest {
        answers[""] = """{"profile":{"account_id":302214028},"rank_tier":null,"leaderboard_rank":null}"""
        answers["/wl"] = """{"win":0,"lose":0}"""
        answers["/matches?limit=20"] = "[]"
        answers["/heroes"] = """[{"hero_id":1,"last_played":0,"games":0,"win":0}]"""

        assertThat(openDota.profile("302214028")).isEqualTo(Profile(rank = null, place = null, wins = 0, losses = 0, matches = emptyList(), heroes = emptyList()))
    }

    @Test
    fun `a match nobody knows the end or the score of is not counted`() = runTest {
        answers["/matches?limit=20"] = """[{"match_id":1,"player_slot":0,"radiant_win":null,"duration":100,"hero_id":1,"start_time":1,"kills":0,"deaths":0,"assists":0},
            {"match_id":2,"player_slot":0,"radiant_win":true,"duration":100,"hero_id":1,"start_time":1,"kills":null,"deaths":null,"assists":null}]"""
        assertThat(openDota.profile("302214028").matches).isEmpty()
    }

    // it was so when many were asked quickly
    @Test
    fun `an empty answer is not a profile`() {
        answers["/wl"] = ""
        assertThrows(SerializationException::class.java) { runTest { openDota.profile("302214028") } }
    }
}
