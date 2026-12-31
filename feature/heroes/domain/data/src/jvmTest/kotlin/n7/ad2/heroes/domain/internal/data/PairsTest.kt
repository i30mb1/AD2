package n7.ad2.heroes.domain.internal.data

import java.io.File
import kotlinx.serialization.json.Json
import n7.ad2.heroes.domain.internal.data.model.HeroDescriptionJson
import n7.ad2.heroes.domain.internal.usecase.toHeroDescription
import n7.ad2.heroes.domain.model.Counterpick
import n7.ad2.heroes.domain.model.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairsTest {

    // nobody has counted enough games of Axe against Sven
    private val sample = """
        {"day":"2026-12-31","heroes":{
        "Axe":{"roles":["durable","initiator"],"advantages":[30,-20,null]},
        "Lina":{"roles":["nuker"],"advantages":[9,-5]},
        "Lion":{"roles":["support"],"advantages":[25]},
        "Sven":{"roles":["carry"],"advantages":[]}
        }}
    """.trimIndent()

    private val shipped = parsePairs(File("../impl/src/main/assets/pairs.json").readText())
    private val clearest = parseMatchups(File("../impl/src/main/assets/matchups.json").readText())
    private val assets = File("../../../../core/database/src/main/assets/heroes")
    private val heroes = parseHeroList(File(assets, "list.json").readText()).map { it.name }

    private fun against(vararg enemies: String) = parsePairs(sample).against(enemies.toList()).heroes
    private fun List<Counterpick>.names() = map { it.heroName }

    @Test
    fun `a hero is told with his picture, his roles and the reason`() {
        assertEquals(
            listOf(Counterpick("Axe", "file:///android_asset/heroes/axe/full.webp", setOf(Role.DURABLE, Role.INITIATOR), strong = listOf("Lina"), weak = emptyList())),
            against("Lina"),
        )
    }

    @Test
    fun `a pair is written once and read from both sides`() {
        assertEquals(listOf("Lion"), against("Axe").names())
        assertEquals(listOf("Axe"), against("Axe").single().strong)
    }

    @Test
    fun `the best against all of them together is the first and the bad side is told too`() {
        // Lion: 2.5 against Sven and 2 against Axe
        val both = against("Axe", "Sven")
        assertEquals("the clearest reason is the first", listOf("Sven", "Axe"), both.first().strong)

        // Axe: 3 against Lina and -2 against Lion
        val axe = against("Lina", "Lion").single { it.heroName == "Axe" }
        assertEquals(listOf("Lina") to listOf("Lion"), axe.strong to axe.weak)
    }

    @Test
    fun `the enemies are never advised`() {
        assertEquals(emptyList<String>(), against("Axe", "Lina", "Lion", "Sven").names())
    }

    @Test
    fun `too few games say nothing`() {
        assertTrue(against("Sven").none { it.heroName == "Axe" })
        assertEquals(listOf("Lina"), against("Lina", "Sven").single { it.heroName == "Axe" }.strong)
        assertEquals("a hero that is newer than the numbers", listOf("Axe"), against("Somebody New", "Lina").names())
    }

    @Test
    fun `less than a point is not a reason`() {
        assertTrue(against("Lion").none { it.heroName == "Lina" })
    }

    /** Everybody loses to Abaddon: Doom does it a bit more rarely than expected, but he is not the one to take against him. */
    @Test
    fun `an advantage the wins do not agree with is not a reason`() {
        val file = parsePairs("""{"day":"2026-12-31","heroes":{
            "Abaddon":{"roles":[],"advantages":[-21,30],"doubtful":["Doom"]},"Doom":{"roles":[],"advantages":[10]},"Lion":{"roles":[],"advantages":[]}
        }}""")

        assertEquals(emptyList<String>(), file.against(listOf("Abaddon")).heroes.names())
        assertEquals(listOf("Lion"), file.against(listOf("Abaddon", "Lion")).heroes.single { it.heroName == "Doom" }.strong)
        assertEquals("it is not told from the other side either", emptyList<String>(), file.against(listOf("Doom", "Lion")).heroes.single { it.heroName == "Abaddon" }.weak)
    }

    // ---- the file of the app

    @Test
    fun `every hero of the app has somebody to take against him`() {
        assertEquals(emptyList<String>(), heroes.filter { shipped.against(listOf(it)).heroes.size < 5 })
    }

    @Test
    fun `the page of a hero and the advice say the same`() {
        assertEquals(clearest.of("Axe")!!.day, shipped.against(emptyList()).day)
        heroes.forEach { enemy ->
            val advised = shipped.against(listOf(enemy)).heroes.names()
            val page = clearest.of(enemy)!!
            assertEquals("$enemy is weak against them", emptyList<String>(), page.weak.map { it.heroName } - advised.toSet())
            assertEquals("$enemy is strong against them", emptyList<String>(), page.strong.map { it.heroName }.filter { it in advised })
            assertEquals("they are strong against $enemy", emptyList<String>(), heroes.filter { hero -> clearest.of(hero)!!.strong.any { it.heroName == enemy } } - advised.toSet())
        }
    }

    @Test
    fun `the roles are of the pages of the heroes`() {
        val json = Json { ignoreUnknownKeys = true }
        val advised = heroes.flatMap { shipped.against(listOf(it)).heroes }.distinctBy { it.heroName }
        assertEquals(heroes.size, advised.size)
        advised.forEach { hero ->
            val roles = json.decodeFromString<HeroDescriptionJson>(File(assets, "${assetKey(hero.heroName)}/en/description.json").readText()).toHeroDescription().roles
            assertEquals(hero.heroName, (roles.filter { it.level > 1 }.ifEmpty { roles }).map { it.role }.toSet(), hero.roles)
        }
    }

    @Test
    fun `the file is small`() {
        assertTrue(File("../impl/src/main/assets/pairs.json").length() < 100_000)
    }
}
