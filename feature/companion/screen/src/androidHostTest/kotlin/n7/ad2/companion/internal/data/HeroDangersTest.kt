package n7.ad2.companion.internal.data

import com.google.common.truth.Truth.assertThat
import java.io.File
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.internal.compose.LEGION
import n7.ad2.companion.internal.compose.catalog
import org.junit.Test

class HeroDangersTest {

    private val legion = hero(LEGION)
    private val sample = HeroDangers.parse(
        """{"day":"2026-12-31","heroes":{"Legion Commander":{"winrate":51.0,"strong":[{"hero":"Lina","advantage":2.0,"winrate":53.0}],"weak":[{"hero":"Zeus","advantage":-3.0,"winrate":47.0},{"hero":"Axe","advantage":-2.0,"winrate":48.0}]}}}""",
    )

    private fun hero(valve: String): Hero = checkNotNull(catalog.hero(valve))

    @Test
    fun `the clearest of the enemies on the page of the hero is named`() {
        val enemies = listOf("lina", "axe", "zuus").map { hero("npc_dota_hero_$it") }

        assertThat(sample.worst(legion, enemies)?.name).isEqualTo("Zeus")
        assertThat(sample.worst(legion, enemies.dropLast(1))?.name).isEqualTo("Axe")
    }

    @Test
    fun `nobody is named when it is not clear`() {
        assertThat(sample.worst(legion, listOf(hero("npc_dota_hero_lina")))).isNull()
        assertThat(sample.worst(hero("npc_dota_hero_lina"), listOf(legion))).isNull()
    }

    @Test
    fun `the heroes of a match are called as in the file of the app`() {
        val file = File("../../heroes/domain/impl/src/main/assets/matchups.json").readText()
        val shipped = HeroDangers.parse(file)
        val all = File("../engine/src/commonMain/resources/companion/heroes.json").readText().let { Regex("npc_dota_hero_\\w+").findAll(it).map { name -> hero(name.value) }.distinct().toList() }

        assertThat(all.size).isAtLeast(128)
        assertThat(all.filter { shipped.worst(it, all) == null }.map { it.name }).isEmpty()
        assertThat(all.filter { it.name !in file }.map { it.name }).isEmpty()
    }
}
