package n7.ad2.heroes.domain.internal.data

import n7.ad2.heroes.domain.model.Matchup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

class MatchupsTest {

    private val sample = """
        {"day":"2026-12-24","heroes":{
        "Anti-Mage":{"winrate":47.6,"strong":[{"hero":"Nature's Prophet","advantage":8.0,"winrate":57.3}],"weak":[{"hero":"Meepo","advantage":-5.0,"winrate":36.2}]}
        }}
    """.trimIndent()

    private val shipped = parseMatchups(File("src/main/assets/matchups.json").readText())
    private val assets = File("../../../../core/database/src/main/assets/heroes")
    private val heroes = parseHeroList(File(assets, "list.json").readText()).map { it.name }

    @Test
    fun `a hero has its winrate and both lists`() {
        val matchups = parseMatchups(sample).of("Anti-Mage")!!

        assertEquals(LocalDate.of(2026, 12, 24), matchups.day)
        assertEquals(47.6, matchups.winrate, 0.001)
        assertEquals(8.0, matchups.strong.single().advantage, 0.001)
        assertEquals(36.2, matchups.weak.single().winrate, 0.001)
    }

    @Test
    fun `an enemy is shown with the picture the app has`() {
        val enemy = parseMatchups(sample).of("Anti-Mage")!!.strong.single()

        assertEquals("Nature's Prophet", enemy.heroName)
        assertEquals("file:///android_asset/heroes/nature's_prophet/full.webp", enemy.avatarUrl)
    }

    @Test
    fun `a hero that is newer than the numbers has no matchups`() {
        assertNull(parseMatchups(sample).of("Somebody New"))
    }

    // The app used to show the matchups of a year of tournaments, 30 games were enough: Sven "lost" to Sniper with 31%, in ordinary matches he has 51%
    @Test
    fun `every hero of the app has enough enemies on both sides, all of them with a picture`() {
        heroes.forEach { hero ->
            val matchups = shipped.of(hero)
            assertNotNull(hero, matchups)
            listOf(matchups!!.strong, matchups.weak).forEach { side ->
                assertTrue("$hero has ${side.size}", side.size in 5..8)
                assertTrue(hero, side.none { it.heroName == hero })
                side.forEach { enemy -> assertTrue("$hero against ${enemy.heroName}", File(assets, "${assetKey(enemy.heroName)}/full.webp").exists()) }
            }
        }
    }

    // Anti-Mage does better against Abaddon than two such heroes should, but still wins only 46%: he is not strong against him
    // The page shows whole percents: "usually wins 52%" and "wins 52%" against somebody he is weak against look like a mistake
    @Test
    fun `an enemy is on a side only when the advantage and the winrate agree`() {
        heroes.forEach { hero ->
            val matchups = shipped.of(hero)!!
            assertTrue(hero, matchups.strong.all { it.advantage >= 1 && it.winrate.roundToInt() > matchups.winrate.roundToInt() })
            assertTrue(hero, matchups.weak.all { it.advantage <= -1 && it.winrate.roundToInt() < matchups.winrate.roundToInt() })
            assertEquals(hero, matchups.strong.sortedByDescending(Matchup::advantage), matchups.strong)
            assertEquals(hero, matchups.weak.sortedBy(Matchup::advantage), matchups.weak)
        }
    }

    @Test
    fun `the numbers are of the game people know`() {
        assertTrue(shipped.of("Anti-Mage")!!.strong.any { it.heroName == "Medusa" })
        assertTrue(shipped.of("Axe")!!.strong.any { it.heroName == "Phantom Lancer" })
    }
}
