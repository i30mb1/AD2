package n7.ad2.heroes.domain.internal.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import n7.ad2.heroes.domain.HeroesData
import org.junit.Assert.assertEquals
import org.junit.Test

/** The guide is put together from several answers of OpenDota, how the phone gets them is not its business. */
class GuideFromAnswersTest {

    private val base = "https://api.opendota.com/api"
    private val answers = mapOf(
        "$base/heroStats" to """[{"id":2,"name":"npc_dota_hero_axe","localized_name":"Axe","1_pick":1000,"1_win":523,"pro_pick":3}]""",
        "$base/heroes/2/itemPopularity" to """{"start_game_items":{"44":100}}""",
        "$base/constants/item_ids" to """{"44":"tango"}""",
        "$base/heroes/2/durations" to """[{"duration_bin":1500,"games_played":100,"wins":60}]""",
        "$base/heroes/2/matches" to """[{"match_id":7}]""",
        "$base/constants/ability_ids" to """{"5007":"axe_berserkers_call"}""",
        "$base/matches/7" to """{"players":[{"hero_id":2,"ability_upgrades_arr":[5007]}]}""",
    )

    private fun data(answers: Map<String, String>) = HeroesData(
        readAsset = { """[{"name":"Axe","attribute":"strength","key":"npc_dota_hero_axe"}]""" },
        httpGet = { url -> answers.getValue(url) },
        language = { "en" },
        io = Dispatchers.IO,
        log = {},
    )

    @Test
    fun `every part of the guide comes from its own answer`() = runBlocking {
        val guide = data(answers).getGuide("Axe").first().single()

        assertEquals("52.3%", guide.heroWinrate)
        assertEquals(listOf("tango"), guide.heroStartingHeroItemsList.map { it.itemName })
        assertEquals(60.0, guide.durationWinrates.single().winrate, 0.001)
        assertEquals(listOf("axe_berserkers_call"), guide.skillBuild.map { it.abilityKey })
    }

    @Test
    fun `a lost answer empties its own part only and without the first one there is no guide`() = runBlocking {
        val guide = data(answers - "$base/heroes/2/durations").getGuide("Axe").first().single()

        assertEquals(0, guide.durationWinrates.size)
        assertEquals(1, guide.skillBuild.size)
        assertEquals(0, data(emptyMap()).getGuide("Axe").first().size)
    }
}
