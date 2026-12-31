package n7.ad2.games.internal.games.guess

import com.google.common.collect.Range
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import kotlin.random.Random
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import n7.ad2.games.internal.games.guess.GuessMark.HIGHER
import n7.ad2.games.internal.games.guess.GuessMark.LOWER
import n7.ad2.games.internal.games.guess.GuessMark.PARTLY
import n7.ad2.games.internal.games.guess.GuessMark.RIGHT
import n7.ad2.games.internal.games.guess.GuessMark.WRONG
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.Role
import org.junit.Test

internal class GuessRulesTest {

    private val day = LocalDate(2026, 12, 31)
    private val assets = File("../../../../core/database/src/main/assets/heroes")

    @Test
    fun `the hidden hero himself is right in every cell`() {
        assertThat(axe.comparedTo(axe).marks).containsExactly(RIGHT, RIGHT, RIGHT, RIGHT, RIGHT)
    }

    @Test
    fun `an arrow shows where the number of the hidden hero is`() {
        assertThat(axe.comparedTo(hidden = invoker).marks).containsExactly(WRONG, WRONG, HIGHER, PARTLY, HIGHER).inOrder()
        assertThat(invoker.comparedTo(hidden = axe).marks).containsExactly(WRONG, WRONG, LOWER, PARTLY, LOWER).inOrder()
    }

    @Test
    fun `the roles are right only when all of them are the same`() {
        val carry = axe.copy(roles = setOf(Role.CARRY))

        assertThat(roles(carry, setOf(Role.CARRY))).isEqualTo(RIGHT)
        assertThat(roles(carry, setOf(Role.CARRY, Role.ESCAPE))).isEqualTo(PARTLY)
        assertThat(roles(axe, setOf(Role.CARRY))).isEqualTo(PARTLY)
        assertThat(roles(carry, setOf(Role.SUPPORT))).isEqualTo(WRONG)
    }

    @Test
    fun `the hero of a day never changes`() {
        val days = List(4) { day.plus(it, DateTimeUnit.DAY) }

        // the players with an older version have the same heroes: other names here mean the past days are broken
        assertThat(days.map(GuessPlan::hero)).containsExactly("Jakiro", "Elder Titan", "Gyrocopter", "Oracle").inOrder()
        assertThat(GuessPlan.heroes.joinToString().hashCode()).isEqualTo(-1767048399)
    }

    @Test
    fun `every hero is hidden once before anyone comes again`() {
        val days = List(GuessPlan.heroes.size) { GuessPlan.hero(day.plus(it, DateTimeUnit.DAY)) }

        assertThat(days).hasSize(128)
        assertThat(days.toSet()).hasSize(128)
    }

    @Test
    fun `every hidden hero is one of the heroes of the app`() {
        val listed = Json.parseToJsonElement(File(assets, "list.json").readText()).jsonArray.map { it.jsonObject.text("name") }

        assertThat(GuessPlan.heroes).isNotEmpty()
        assertThat(listed).containsAtLeastElementsIn(GuessPlan.heroes)
    }

    @Test
    fun `the cells lead a careful player to the hero in three to six tries`() {
        val heroes = shipped()
        val random = Random(1)
        // names any hero that fits all the cells so far
        val tries = List(10) { heroes }.flatten().map { hidden ->
            var left = heroes
            var count = 0
            do {
                val named = left.random(random)
                val marks = named.comparedTo(hidden).marks
                left = left.filter { it != named && named.comparedTo(it).marks == marks }
                count++
            } while (named != hidden)
            count
        }

        assertThat(tries.average()).isIn(Range.closed(3.0, 6.0))
        val solved = tries.count { it <= GuessPlan.TRIES } / tries.size.toDouble()
        assertWithMessage("the part of the days solved").that(solved).isAtLeast(0.9)
    }

    @Test
    fun `fewer tries give more points and an unsolved day gives none`() {
        assertThat((1..GuessPlan.TRIES).map { GuessPlan.points(it, isSolved = true) }).containsExactly(800, 700, 600, 500, 400, 300, 200, 100).inOrder()
        assertThat(GuessPlan.points(GuessPlan.TRIES, isSolved = false)).isEqualTo(0)
    }

    @Test
    fun `a day is over with the hero named or with the last try`() {
        val hidden = GuessPlan.hero(day)
        val others = GuessPlan.heroes.filter { it != hidden }

        assertThat(GuessDay(day).isOver).isFalse()
        assertThat(GuessDay(day, others.take(7)).isOver).isFalse()
        GuessDay(day, others.take(8)).run {
            assertThat(isOver).isTrue()
            assertThat(isSolved).isFalse()
        }
        GuessDay(day, others.take(2) + hidden).run {
            assertThat(isOver).isTrue()
            assertThat(isSolved).isTrue()
        }
    }

    @Test
    fun `the text to share has squares and no names`() {
        val tries = listOf(axe, invoker).map { it.comparedTo(invoker) }

        assertThat(guessShareText("Who is it", tries, isSolved = true)).isEqualTo("Who is it\n2/8 · 700\n🟥🟥🔼🟨🔼\n🟩🟩🟩🟩🟩")
        assertThat(guessShareText("Who is it", List(8) { tries.first() }, isSolved = false)).startsWith("Who is it\nX/8 · 0\n🟥🟥🔼🟨🔼\n")
    }

    @Test
    fun `a hero is found by a part of the name, without its signs and from its beginning first`() {
        val heroes = listOf("Anti-Mage", "Lina", "Nature's Prophet", "Queen of Pain", "Skywrath Mage", "Templar Assassin", "Magnus")
        fun found(query: String) = suggestions(query, heroes) { it }

        assertThat(found("antima")).containsExactly("Anti-Mage")
        assertThat(found(" NATURES p")).containsExactly("Nature's Prophet")
        assertThat(found("ma")).containsExactly("Magnus", "Anti-Mage", "Skywrath Mage").inOrder()
        assertThat(found("  ")).isEmpty()
        assertThat(found("-")).isEmpty()
        assertThat(found("пудж")).isEmpty()
    }

    private fun roles(named: GuessHero, hidden: Set<Role>) = named.comparedTo(axe.copy(roles = hidden)).marks.getOrNull(GuessColumn.ROLES.ordinal)

    /** The heroes as they come with the app */
    private fun shipped(): List<GuessHero> = GuessPlan.heroes.map { name ->
        val file = File(assets, "${name.lowercase().replace(" ", "_")}/en/description.json")
        val json = Json.parseToJsonElement(file.readText()).jsonObject
        GuessHero(
            name = name,
            imageUrl = "",
            attribute = HeroAttribute.valueOf(json.text("primaryAttribute").uppercase()),
            attackType = AttackType.valueOf(json.text("attackType").uppercase()),
            complexity = json.getValue("complexity").jsonPrimitive.int,
            roles = json.getValue("roles").jsonArray.map { Role.valueOf(it.jsonObject.text("role").uppercase()) }.toSet(),
            attackRange = json.getValue("stats").jsonObject.getValue("attackRange").jsonPrimitive.double.toInt(),
        )
    }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
}
