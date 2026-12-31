package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

class BenchmarkTest {

    private val core = Benchmark(gold = listOf(350, 390, 420, 450, 480, 500, 530, 560, 600), lastHits = listOf(30, 36, 40, 44, 46, 50, 54, 58, 66))
    private val support = Benchmark(gold = listOf(260, 300, 330, 360, 380, 410, 430, 450, 480), lastHits = listOf(18, 24, 28, 30, 34, 38, 40, 44, 50))
    private val both = mapOf(Role.CORE to core, Role.SUPPORT to support)

    private fun match(gold: Int = 0, lastHits: Int = 0, hero: String = LEGION, isFinished: Boolean = true) =
        MatchSummary("1", hero, isFinished, true, 0, 0, 0, durationSeconds = 2400, goldPerMinute = gold, lastHits = lastHits, items = emptyList(), isComplete = true)

    private val story = MatchStory(emptyList(), emptyList(), isRadiant = true, isTurbo = false, isWhole = true, until = 2395)

    @Test
    fun `how many of ten had less gold`() {
        assertThat(core.compare(match(gold = 545)).gold).isEqualTo(7)
        assertThat(support.compare(match(gold = 545)).gold).isEqualTo(9)
        assertThat(core.compare(match(gold = 1200)).gold).isEqualTo(9)
    }

    @Test
    fun `the known numbers are rounded down, the same ten is not more`() {
        assertThat(core.compare(match(gold = 509)).gold).isEqualTo(5)
        assertThat(core.compare(match(gold = 510)).gold).isEqualTo(6)
        // 5.0 a minute, 5.18 and 5.2
        assertThat(core.compare(match(lastHits = 200)).lastHits).isEqualTo(5)
        assertThat(core.compare(match(lastHits = 207)).lastHits).isEqualTo(5)
        assertThat(core.compare(match(lastHits = 208)).lastHits).isEqualTo(6)
    }

    @Test
    fun `last hits are compared by their number a minute`() {
        assertThat(core.compare(match(lastHits = 184)).lastHits).isEqualTo(4)
        assertThat(core.compare(match(lastHits = 184).copy(durationSeconds = 3600)).lastHits).isNull()
        assertThat(core.compare(match(lastHits = 184).copy(durationSeconds = 0)).lastHits).isNull()
    }

    @Test
    fun `nobody hears that everybody had more`() {
        assertThat(core.compare(match(gold = 300, lastHits = 90))).isEqualTo(Comparison(gold = null, lastHits = null))
    }

    @Test
    fun `the role is the one whose numbers are nearer`() {
        assertThat(both.guess(match(gold = 520, lastHits = 210))).isEqualTo(Role.CORE)
        assertThat(both.guess(match(gold = 330, lastHits = 100))).isEqualTo(Role.SUPPORT)
        // a rich support still leaves the creeps to others, a poor core does not
        assertThat(both.guess(match(gold = 440, lastHits = 100))).isEqualTo(Role.SUPPORT)
        assertThat(both.guess(match(gold = 420, lastHits = 190))).isEqualTo(Role.CORE)
    }

    @Test
    fun `only a whole ordinary match is compared`() {
        assertThat(benchmarks(match(), story)).isNotNull()
        assertThat(benchmarks(match(), story = null)).isNull()
        assertThat(benchmarks(match(), story.copy(isTurbo = true))).isNull()
        assertThat(benchmarks(match(isFinished = false), story)).isNull()
        assertThat(benchmarks(match(), story.copy(isWhole = false))).isNull()
        assertThat(benchmarks(match(hero = "npc_dota_hero_nobody"), story)).isNull()
    }

    @Test
    fun `the numbers of almost every hero are there and grow`() {
        val heroes = Json.parseToJsonElement(readResource("heroes")).jsonArray.map { it.jsonObject.getValue("valve").jsonPrimitive.content }
        val known = heroes.associateWith { benchmarks(match(hero = it), story) }.filterValues { it != null }

        assertThat(known.size).isAtLeast(heroes.size - 5)
        known.forEach { (hero, roles) ->
            assertWithMessage(hero).that(roles!!.keys).containsExactly(Role.CORE, Role.SUPPORT)
            roles.values.flatMap { listOf(it.gold, it.lastHits) }.forEach {
                assertWithMessage(hero).that(it).hasSize(9)
                assertWithMessage(hero).that(it).isInOrder()
            }
            roles.values.forEach { assertWithMessage(hero).that(it.gold[4]).isIn(200..900) }
        }
    }
}
