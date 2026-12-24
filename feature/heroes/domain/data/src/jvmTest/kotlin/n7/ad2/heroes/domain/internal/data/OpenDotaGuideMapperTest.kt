package n7.ad2.heroes.domain.internal.data

import kotlinx.serialization.json.Json
import n7.ad2.heroes.domain.internal.data.model.OpenDotaDuration
import n7.ad2.heroes.domain.model.SkillUpgrade
import n7.ad2.heroes.domain.internal.data.model.OpenDotaHeroStat
import n7.ad2.heroes.domain.internal.data.model.OpenDotaItemPopularity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenDotaGuideMapperTest {

    private val json = Json { ignoreUnknownKeys = true }

    // Abaddon: bracket 1 55.0%, bracket 3 40.0%, together 750/1500 -> 50.0%. The others are only there to be passed by.
    private val statsJson = """
        [
          {"id":102,"name":"npc_dota_hero_abaddon","localized_name":"Abaddon","1_pick":1000,"1_win":550,"3_pick":500,"3_win":200,"pro_pick":12,"pro_win":9,"pro_ban":4},
          {"id":2,"name":"npc_dota_hero_axe","localized_name":"Axe"},
          {"id":3,"name":"npc_dota_hero_bane","localized_name":"Bane"},
          {"id":1,"name":"npc_dota_hero_antimage","localized_name":"Anti-Mage"}
        ]
    """.trimIndent()

    private val itemPopularityJson = """
        {
          "start_game_items": {"44":100,"16":80},
          "early_game_items": {"63":70},
          "mid_game_items": {"48":60},
          "late_game_items": {"116":50}
        }
    """.trimIndent()

    private val itemIdsJson = """
        {"44":"tango","16":"branches","63":"power_treads","48":"travel_boots","116":"assault"}
    """.trimIndent()

    // bins are seconds: 5 and 15 min fall into "up to 20", 25 into 20-30, 45 has too few games and is dropped
    private val durationsJson = """
        [
          {"duration_bin":300,"games_played":40,"wins":20},
          {"duration_bin":900,"games_played":60,"wins":20},
          {"duration_bin":1500,"games_played":100,"wins":60},
          {"duration_bin":2700,"games_played":10,"wins":10}
        ]
    """.trimIndent()

    private val q = "abaddon_death_coil"
    private val w = "abaddon_aphotic_shield"
    private val e = "abaddon_frostmourne"
    private val r = "abaddon_borrowed_time"
    private val t = "special_bonus_unique_abaddon"

    // the second build matches the per-level majority best, so it is the one shown
    private val upgradeSequences = listOf(
        listOf(w, w, w, q, q, r, t),
        listOf(q, w, q, w, q, r, t),
        listOf(q, w, q, e, q, r, t),
        listOf(q, e, q, w, q, r, e),
    )

    private fun buildGuide(heroName: String, sequences: List<List<String>> = upgradeSequences) = OpenDotaGuideMapper.toGuide(
        heroName = heroName,
        stats = json.decodeFromString<List<OpenDotaHeroStat>>(statsJson),
        itemPopularity = json.decodeFromString<OpenDotaItemPopularity>(itemPopularityJson),
        itemIds = json.decodeFromString<Map<String, String>>(itemIdsJson),
        durations = json.decodeFromString<List<OpenDotaDuration>>(durationsJson),
        upgradeSequences = sequences,
    )

    // heroStats of OpenDota still say "Outworld Devourer": the guide of Outworld Destroyer was not found. The game's key of a hero is the same everywhere.
    @Test
    fun `a hero is found and named as in the app`() {
        val stats = json.decodeFromString<List<OpenDotaHeroStat>>(
            """
            [
              {"id":76,"name":"npc_dota_hero_obsidian_destroyer","localized_name":"Outworld Devourer","1_pick":100,"1_win":50}
            ]
            """.trimIndent(),
        )
        val heroNames = mapOf("npc_dota_hero_obsidian_destroyer" to "Outworld Destroyer")

        val guide = OpenDotaGuideMapper.toGuide(
            heroName = "Outworld Destroyer",
            stats = stats,
            itemPopularity = null,
            itemIds = emptyMap(),
            durations = emptyList(),
            upgradeSequences = emptyList(),
            heroNames = heroNames,
        )

        assertNotNull(guide)
        assertEquals("Outworld Destroyer", guide!!.heroName)
        assertTrue(OpenDotaGuideMapper.matches(stats.first(), "Outworld Destroyer", heroNames))
    }

    @Test
    fun `maps winrate from skill-bracket totals`() {
        val guide = buildGuide("abaddon")!!
        assertEquals("Abaddon", guide.heroName)
        assertEquals("50.0%", guide.heroWinrate)
    }

    @Test
    fun `item ids are resolved to internal names`() {
        val guide = buildGuide("abaddon")!!
        assertTrue(guide.heroStartingHeroItemsList.map { it.itemName }.contains("tango"))
        assertTrue(guide.heroItemsList.map { it.itemName }.contains("power_treads"))
    }

    @Test
    fun `winrate per rank skips brackets without games`() {
        val guide = buildGuide("abaddon")!!
        assertEquals(listOf(1, 3), guide.rankWinrates.map { it.rank })
        assertEquals(55.0, guide.rankWinrates[0].winrate, 0.001)
        assertEquals(40.0, guide.rankWinrates[1].winrate, 0.001)
    }

    @Test
    fun `pro picks wins and bans are passed through`() {
        val guide = buildGuide("abaddon")!!
        assertEquals(12, guide.proPicks)
        assertEquals(9, guide.proWins)
        assertEquals(4, guide.proBans)
    }

    @Test
    fun `durations are grouped by ten minutes and thin groups dropped`() {
        val guide = buildGuide("abaddon")!!
        assertEquals(listOf(0, 20), guide.durationWinrates.map { it.fromMinute })
        assertEquals(40.0, guide.durationWinrates[0].winrate, 0.001)
        assertEquals(60.0, guide.durationWinrates[1].winrate, 0.001)
    }

    @Test
    fun `skill build is the real build closest to what most players take`() {
        val guide = buildGuide("abaddon")!!
        assertEquals(listOf(q, w, q, w, q, r, t), guide.skillBuild.map { it.abilityKey })
        assertEquals(SkillUpgrade.Kind.TALENT, guide.skillBuild.last().kind)
        assertTrue(guide.skillBuild.first().imageUrl.endsWith("abaddon_death_coil.png"))
    }

    @Test
    fun `a build that skips an ability most players take is not shown`() {
        // the first build agrees with the majority on every level, but never takes Mist Coil, unlike the other two
        val sequences = listOf(
            listOf(w, e, w, e, w, e, r, e, w),
            listOf(w, e, w, e, w, e, r, q, q),
            listOf(w, q, w, q, w, e, r, e, e),
        )
        val guide = buildGuide("abaddon", sequences = sequences)!!
        assertEquals(listOf(w, e, w, e, w, e, r, q, q), guide.skillBuild.map { it.abilityKey })
    }

    @Test
    fun `attribute points are not talents`() {
        val guide = buildGuide("abaddon", sequences = listOf(listOf(q, "special_bonus_attributes", t)))!!
        assertEquals(listOf(SkillUpgrade.Kind.ABILITY, SkillUpgrade.Kind.ATTRIBUTES, SkillUpgrade.Kind.TALENT), guide.skillBuild.map { it.kind })
    }

    @Test
    fun `skill build is empty without parsed matches`() {
        assertTrue(buildGuide("abaddon", sequences = emptyList())!!.skillBuild.isEmpty())
    }

    @Test
    fun `matches by display name and by npc internal name`() {
        assertNotNull(buildGuide("Abaddon"))
        assertNotNull(buildGuide("abaddon"))
    }

    @Test
    fun `unknown hero yields null`() {
        assertNull(buildGuide("not_a_hero"))
    }
}
