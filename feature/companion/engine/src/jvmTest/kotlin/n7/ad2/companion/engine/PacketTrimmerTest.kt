package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PacketTrimmerTest {

    @Test
    fun `nothing about the person is left`() {
        val json = """{"auth":{"token":"key"},"previously":{"player":{"name":"Me"}},"added":{"a":true},"wearables":{"w":1},
            "map":{"name":"start"},
            "player":{"steamid":"76","accountid":"5","name":"Me","pro_name":"Me","activity":"playing","team_name":"dire","gold":5,"kill_list":{"victimid_3":1}},
            "hero":{"name":"npc_dota_hero_lich"},
            "events":[{"event_type":"chat_message","message":"hi","player_id":0},{"event_type":"roshan_killed","game_time":5}]}"""

        assertThat(PacketTrimmer.trim(json)).isEqualTo(
            """{"map":{"name":"start"},"player":{"activity":"playing","team_name":"dire","gold":5,"kill_list":{"victimid_3":1}},""" +
                """"hero":{"name":"npc_dota_hero_lich"},"events":[{"event_type":"roshan_killed","game_time":5}]}""",
        )
    }

    @Test
    fun `players of a watched game have no names either`() {
        assertThat(PacketTrimmer.trim("""{"map":{},"player":{"team2":{"player0":{"steamid":"1","accountid":2,"name":"A","gold":5}}}}"""))
            .isEqualTo("""{"map":{},"player":{"team2":{"player0":{"gold":5}}}}""")
    }

    @Test
    fun `nothing to keep without a map`() {
        listOf("""{"player":{}}""", """{"map":null}""", "{", "[]").forEach { assertThat(PacketTrimmer.trim(it)).isNull() }
    }
}
