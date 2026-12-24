package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test

class SkillAdvisorTest {

    private val build = SkillBuild(
        steps = listOf("b", "a", "b", "a", "b", "ult", "b", "a", "a", "c", "10left", "c", "ult", "c", "c", "15right", "ult", "20", "25left"),
        names = mapOf("a" to "Arc", "b" to "Bolt", "c" to "Charge", "ult" to "Storm"),
        ultimate = "ult",
        keys = mapOf("a" to 'Q', "b" to 'W', "c" to 'E', "ult" to 'R'),
    )

    private fun next(level: Int, a: Int = 0, b: Int = 0, c: Int = 0, ult: Int = 0, talents: Set<Int> = emptySet(), attributes: Int = 0) =
        nextSkill(build, GsiHero(level = level, attributes = attributes), mapOf("a" to a, "b" to b, "c" to c, "ult" to ult, "plus_high_five" to 1), talents)

    private fun ability(key: String) = Skill.Ability(key, build.names.getValue(key), build.keys[key])

    @Test
    fun `the first point goes where the professionals put it`() {
        assertThat(next(level = 1)).isEqualTo(ability("b"))
        assertThat(next(level = 2, b = 1)).isEqualTo(ability("a"))
    }

    @Test
    fun `no free point - nothing to say`() {
        assertThat(next(level = 1, a = 1)).isNull()
        assertThat(next(level = 17, a = 4, b = 4, c = 4, ult = 2, talents = setOf(2, 3), attributes = 1)).isNull()
    }

    @Test
    fun `the third point of the level 6 of Invoker is told about`() {
        val invoker = build.copy(extraPoints = listOf(6, 12, 18), ultimate = null)
        fun at(level: Int, a: Int, b: Int) = nextSkill(invoker, GsiHero(level = level), mapOf("a" to a, "b" to b, "c" to 0, "ult" to 0), emptySet())
        assertThat(at(level = 5, a = 2, b = 3)).isNull()
        assertThat(at(level = 6, a = 3, b = 3)).isNotNull()
        assertThat(at(level = 6, a = 3, b = 4)).isNull()
    }

    @Test
    fun `with the abilities of others there is nothing to advise, not even a talent`() {
        assertThat(nextSkill(build, GsiHero(level = 10), mapOf("somebody_else" to 4), emptySet())).isNull()
    }

    /** Plays every hero from the first level to the last one and takes every advice. */
    @Test
    fun `every hero has an answer for every free point`() {
        val text = File("src/commonMain/resources/companion/skills.json").readText()
        Json.parseToJsonElement(text).jsonObject.keys.forEach { valve ->
            val skills = ResourceCatalog().hero(valve)!!.skills!!
            val levels = skills.names.keys.associateWith { 0 }.toMutableMap()
            val most = if (skills.extraPoints.isEmpty()) 4 else 8
            for (level in 1..30) {
                val talents = (1..8).filter { 10 + (it - 1) / 2 * 5 <= level && it % 2 == 1 || it % 2 == 0 && level >= 26 + it / 2 }.toSet()
                while (true) {
                    val next = nextSkill(skills, GsiHero(level = level, attributes = (level - 15).coerceIn(0, 7)), levels, talents) as? Skill.Ability ?: break
                    levels[next.valve] = levels.getValue(next.valve) + 1
                }
                assertWithMessage("$valve at $level $levels").that(levels.filterKeys { it != skills.ultimate }.values.max()).isAtMost(most)
            }
            assertWithMessage("$valve $levels").that(levels.filterKeys { it != skills.ultimate }.values.distinct()).containsExactly(most)
            skills.ultimate?.let { assertWithMessage(valve).that(levels[it]).isEqualTo(skills.ultimateLevels.size) }
        }
    }

    @Test
    fun `a point put elsewhere does not break the order`() {
        assertThat(next(level = 2, c = 1)).isEqualTo(ability("b"))
        assertThat(next(level = 3, b = 1, c = 1)).isEqualTo(ability("a"))
    }

    @Test
    fun `an ability grows every second level only`() {
        assertThat(next(level = 4, a = 1, b = 2)).isEqualTo(ability("a"))
        assertThat(next(level = 4, a = 2, b = 1)).isEqualTo(ability("b"))
        assertThat(next(level = 2, b = 1, a = 0)).isEqualTo(ability("a"))
        assertThat(next(level = 6, a = 2, b = 3)).isEqualTo(ability("ult"))
    }

    @Test
    fun `the ultimate is first when it can be taken`() {
        assertThat(next(level = 6, b = 2, a = 1, c = 2)).isEqualTo(ability("ult"))
        assertThat(next(level = 5, b = 2, a = 1, c = 1)).isEqualTo(ability("a"))
    }

    /** Numbers as Dota counts them: 1 and 2 are the level 10, 3 and 4 the level 15. */
    @Test
    fun `talents by their side`() {
        assertThat(next(level = 11, a = 4, b = 4, c = 1, ult = 1)).isEqualTo(Skill.Talent(10, Skill.Side.LEFT, emptySet()))
        assertThat(next(level = 16, a = 4, b = 4, c = 4, ult = 2, talents = setOf(2))).isEqualTo(Skill.Talent(15, Skill.Side.RIGHT, setOf(10)))
        assertThat(next(level = 20, a = 4, b = 4, c = 4, ult = 3, talents = setOf(2, 3), attributes = 2)).isEqualTo(Skill.Talent(20, null, setOf(10, 15)))
    }

    @Test
    fun `a talent does not take the point of an ability`() {
        assertThat(next(level = 10, a = 4, b = 4, ult = 1, talents = setOf(2))).isEqualTo(ability("c"))
        assertThat(next(level = 10, a = 4, b = 4, c = 1, ult = 1)).isEqualTo(Skill.Talent(10, Skill.Side.LEFT, emptySet()))
        assertThat(next(level = 10, a = 4, b = 4, c = 1, ult = 1, talents = setOf(2))).isNull()
    }

    @Test
    fun `two talents are free - the second is told about after the first`() {
        assertThat(next(level = 15, a = 4, b = 4, c = 4, ult = 2)).isEqualTo(Skill.Talent(10, Skill.Side.LEFT, emptySet()))
        assertThat(next(level = 15, a = 4, b = 4, c = 4, ult = 2, talents = setOf(2))).isEqualTo(Skill.Talent(15, Skill.Side.RIGHT, setOf(10)))
        assertThat(next(level = 15, a = 4, b = 4, c = 4, ult = 2, talents = setOf(2, 3))).isNull()
    }

    @Test
    fun `the other talents come after the level 26`() {
        val taken = setOf(2, 3, 5, 8)
        val all = setOf(10, 15, 20, 25)
        assertThat(next(level = 26, a = 4, b = 4, c = 4, ult = 3, talents = taken, attributes = 7)).isNull()
        assertThat(next(level = 27, a = 4, b = 4, c = 4, ult = 3, talents = taken, attributes = 7)).isEqualTo(Skill.Talent(10, null, all))
        assertThat(next(level = 28, a = 4, b = 4, c = 4, ult = 3, talents = taken + 1, attributes = 7)).isEqualTo(Skill.Talent(15, null, all))
    }

    @Test
    fun `the ultimate grows at its own levels`() {
        assertThat(next(level = 11, a = 4, b = 3, c = 2, ult = 1, talents = setOf(2))).isEqualTo(ability("b"))
        assertThat(next(level = 12, a = 4, b = 4, c = 2, ult = 1, talents = setOf(2))).isEqualTo(ability("ult"))
        assertThat(next(level = 17, a = 4, b = 4, c = 4, ult = 2, talents = setOf(2, 3))).isNull()
        assertThat(next(level = 18, a = 4, b = 4, c = 4, ult = 2, talents = setOf(2, 3))).isEqualTo(ability("ult"))
        val early = build.copy(ultimateLevels = listOf(4, 11, 18))
        assertThat(nextSkill(early, GsiHero(level = 4), mapOf("a" to 1, "b" to 2, "c" to 0, "ult" to 0), emptySet())).isEqualTo(ability("ult"))
    }

    @Test
    fun `an ability Dota does not send now - better silent than wrong`() {
        assertThat(nextSkill(build, GsiHero(level = 3), mapOf("a" to 1, "b" to 1), emptySet())).isNull()
    }

    @Test
    fun `everything is taken`() {
        assertThat(next(level = 30, a = 4, b = 4, c = 4, ult = 3, talents = (1..8).toSet(), attributes = 7)).isNull()
    }
}
