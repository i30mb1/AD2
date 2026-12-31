package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HabitsTest {

    private val alone = listOf(DeathCause.ALONE)
    private val rich = listOf(DeathCause.GOLD_UNSPENT)
    private val unknown = emptyList<DeathCause>()

    private fun match(vararg deaths: List<DeathCause>, isRadiant: Boolean = true, isTurbo: Boolean = false, isWhole: Boolean = true, place: MapShare? = null) =
        MatchSummary("1", LEGION, isFinished = true, isWin = true, 0, deaths.size, 0, durationSeconds = 2400, goldPerMinute = 0, lastHits = 0, items = emptyList(), isComplete = true) to
            MatchStory(emptyList(), deaths.map { StoryDeath(600, place, 30, 0, it) }, isRadiant, isTurbo, isWhole, until = 2400)

    @Test
    fun `the causes are counted over the matches, the most frequent is the first`() {
        val habits = habits(listOf(match(alone, rich, unknown), match(rich + alone), match(unknown, alone)))!!
        assertThat(habits.matches).isEqualTo(3)
        assertThat(habits.deaths).isEqualTo(6)
        assertThat(habits.causes).containsExactly(DeathCause.ALONE to 3, DeathCause.GOLD_UNSPENT to 2).inOrder()
    }

    @Test
    fun `the more important one of the equal is the first`() {
        val both = rich + alone
        assertThat(habits(listOf(match(both), match(both), match(both)))!!.causes.first()).isEqualTo(DeathCause.ALONE to 3)
    }

    @Test
    fun `two matches are not enough, Turbo and half of a match do not count`() {
        val good = match(alone, alone)
        assertThat(habits(listOf(good, good))).isNull()
        assertThat(habits(listOf(good, good, match(alone, isTurbo = true), match(alone, isWhole = false), good.first to null))).isNull()
        assertThat(habits(listOf(good, match(alone, isTurbo = true), good, good))!!.deaths).isEqualTo(6)
    }

    @Test
    fun `only the last ten matches are looked at`() {
        val old = match(rich, rich, rich)
        val habits = habits(List(10) { match(alone) } + List(5) { old })!!
        assertThat(habits.matches).isEqualTo(10)
        assertThat(habits.causes).containsExactly(DeathCause.ALONE to 10)
    }

    @Test
    fun `one bad match is not a habit`() {
        assertThat(habits(listOf(match(alone, alone, alone, alone), match(unknown), match(rich)))).isNull()
        assertThat(habits(listOf(match(alone, alone), match(alone), match(rich)))).isNull()
    }

    @Test
    fun `a rare cause is not a habit`() {
        val many = List(6) { unknown }.toTypedArray()
        assertThat(habits(listOf(match(alone, *many), match(alone, *many), match(alone, *many)))).isNull()
        assertThat(habits(List(3) { match(alone, unknown, unknown, unknown, unknown) })).isNotNull()
    }

    @Test
    fun `nobody died`() {
        assertThat(habits(List(4) { match() })).isNull()
    }

    @Test
    fun `the places of the two sides are kept apart`() {
        val near = MapShare(.3f, .7f)
        val far = MapShare(.8f, .2f)
        val habits = habits(listOf(match(alone, alone, place = near), match(alone, isRadiant = false, place = far), match(alone)))!!
        assertThat(habits.onRadiant).containsExactly(near, near)
        assertThat(habits.onDire).containsExactly(far)
    }
}
