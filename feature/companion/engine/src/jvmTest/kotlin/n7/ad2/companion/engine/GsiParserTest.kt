package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GsiParserTest {

    @Test
    fun `reads the fields of a match`() {
        val packet = GsiParser.parse(
            """{"auth":{"token":"key"},"provider":{"appid":570},
            "map":{"name":"start","matchid":"77","game_time":105,"clock_time":-3,"game_state":"DOTA_GAMERULES_STATE_PRE_GAME","paused":true,"win_team":"none","customgamename":"","x":1},
            "player":{"accountid":"5","activity":"playing","kills":1,"deaths":2,"assists":3,"last_hits":4,"team_name":"dire","gold":600,"gpm":7,"gold_reliable":500,"gold_unreliable":100},
            "hero":{"id":104,"name":"npc_dota_hero_legion_commander","xpos":-7104,"ypos":-6088.5,"alive":false,"respawn_seconds":9,"buyback_cost":246,"buyback_cooldown":113,
              "health_percent":55,"silenced":true,"stunned":true,"hexed":true,"disarmed":true,"aghanims_scepter":true,"aghanims_shard":true},
            "items":{"slot0":{"name":"item_tango","purchaser":0},"slot1":{"name":"empty"}},
            "minimap":{"o1":{"image":"minimap_secretshop","team":5,"unitname":"","xpos":4886,"ypos":-1207}},
            "buildings":{"radiant":{"dota_goodguys_tower1_top":{"health":900,"max_health":1800}}}}""",
        )

        assertThat(packet).isEqualTo(
            GsiPacket(
                token = "key",
                map = GsiMap("start", "77", 105, -3, "DOTA_GAMERULES_STATE_PRE_GAME", true, "none", ""),
                player = GsiPlayer("5", "playing", 1, 2, 3, 4, "dire", 600, 7, reliableGold = 500, unreliableGold = 100),
                hero = GsiHero("npc_dota_hero_legion_commander", -7104f, -6088.5f, false, 9, 246, 8, 55, true, true, true, true, true, true),
                items = mapOf("slot0" to GsiItem("item_tango", 0), "slot1" to GsiItem("empty")),
                minimap = listOf(GsiMark("minimap_secretshop", 5, "", 4886f, -1207f)),
                buildings = mapOf("radiant" to mapOf("dota_goodguys_tower1_top" to 1800)),
            ),
        )
    }

    /** Dota sends the moment of the game when the buyback is ready again, and it stays the same till the end of the match */
    @Test
    fun `the buyback is ready again when its moment has come`() {
        val left = { time: Int -> GsiParser.parse("""{"map":{"game_time":$time},"hero":{"buyback_cooldown":2925}}""")!!.hero!!.buybackCooldown }

        assertThat(left(2445)).isEqualTo(480)
        assertThat(left(2675)).isEqualTo(250)
        assertThat(left(2925)).isEqualTo(0)
        assertThat(left(3000)).isEqualTo(0)
    }

    @Test
    fun `kills and the score`() {
        val packet = GsiParser.parse(
            """{"map":{"radiant_score":2,"dire_score":3},"events":[
            {"game_time":268,"event_type":"generic_event","data":"{\"type\":\"CHAT_MESSAGE_HERO_KILL\",\"playerid1\":1,\"playerid2\":0,\"time\":108.5}"},
            {"game_time":268,"event_type":"generic_event","data":"{\"type\":\"CHAT_MESSAGE_FIRSTBLOOD\",\"playerid1\":0}"},
            {"game_time":268,"event_type":"generic_event","data":"broken"},
            {"game_time":268,"event_type":"chat_message","player_id":1}]}""",
        )!!

        assertThat(packet.kills).containsExactly(GsiKill(victim = 1, time = 108.5f))
        assertThat(packet.map).isEqualTo(GsiMap(radiantScore = 2, direScore = 3))
    }

    @Test
    fun `buybacks of both teams`() {
        val packet = GsiParser.parse(
            """{"events":[
            {"game_time":900,"event_type":"generic_event","data":"{\"type\":\"CHAT_MESSAGE_BUYBACK\",\"value\":0,\"playerid1\":7,\"playerid2\":-1,\"time\":740.5}"},
            {"game_time":900,"event_type":"generic_event","data":"{\"type\":\"CHAT_MESSAGE_BUYBACK\",\"time\":740.5}"}]}""",
        )!!

        assertThat(packet.buybacks).containsExactly(GsiBuyback(player = 7, time = 740.5f))
        assertThat(packet.kills).isEmpty()
    }

    @Test
    fun `levels of abilities and the talents that are taken`() {
        val packet = GsiParser.parse(
            """{"hero":{"level":16,"attributes_level":1,"smoked":true,"talent_1":false,"talent_2":true,"talent_3":true,"talent_4":false},
            "abilities":{"ability0":{"name":"legion_commander_duel","level":2,"ultimate":true},"ability1":{"level":1}}}""",
        )!!

        assertThat(packet.abilities).containsExactly("legion_commander_duel", 2)
        assertThat(packet.talents).containsExactly(2, 3)
        assertThat(packet.hero).isEqualTo(GsiHero(level = 16, attributes = 1, isSmoked = true))
    }

    @Test
    fun `trying a hero has no number, so nothing of it is kept`() {
        assertThat(GsiParser.parse("""{"map":{"name":"hero_demo_main","matchid":"77"}}""")?.map?.matchId).isEqualTo("0")
    }

    @Test
    fun `garbage is not a packet`() {
        listOf("", "{", "[]", "\"text\"", "null", "{\"map\":").forEach { assertThat(GsiParser.parse(it)).isNull() }
    }

    @Test
    fun `the menu has empty sections and no map`() {
        assertThat(GsiParser.parse("""{"player":{},"draft":{},"hero":{"id":0},"items":{}}""")).isEqualTo(GsiPacket(player = GsiPlayer(), hero = GsiHero(), items = emptyMap()))
    }

    @Test
    fun `a field of a wrong type is left out and the others stay`() {
        val packet = GsiParser.parse(
            """{"map":{"name":"start","clock_time":"soon","paused":7,"matchid":77,"game_time":null},"hero":[],"items":{"slot0":5,"slot1":{"name":{}}},
            "minimap":{"o1":[],"o2":{"image":"a","xpos":{}}},"buildings":{"radiant":5,"dire":{"t":{}}},"player":{"gold":[1],"kills":2}}""",
        )

        assertThat(packet).isEqualTo(
            GsiPacket(
                map = GsiMap(name = "start", matchId = "77"),
                player = GsiPlayer(kills = 2),
                items = mapOf("slot1" to GsiItem()),
                minimap = listOf(GsiMark(image = "a")),
                buildings = mapOf("dire" to emptyMap()),
            ),
        )
    }

    @Test
    fun `a game of somebody else has its players in teams`() {
        assertThat(GsiParser.parse("""{"player":{"team2":{"player0":{}}},"hero":{}}""")?.isWatching).isTrue()
        assertThat(GsiParser.parse("""{"player":{},"hero":{"team3":{}}}""")?.isWatching).isTrue()
        assertThat(GsiParser.parse("""{"player":{},"hero":{}}""")?.isWatching).isFalse()
    }
}
