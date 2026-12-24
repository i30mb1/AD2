package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AdviceTest {

    private val hero = FakeCatalog.hero(LEGION)!!.let { it.copy(builds = it.builds.copy(minutes = mapOf("phase_boots" to 5, "blink" to 12, "assault" to 25))) }

    private fun advice(
        vararg deaths: List<DeathCause>,
        purchases: List<StoryPurchase> = emptyList(),
        isWhole: Boolean = true,
        isTurbo: Boolean = false,
        isFinished: Boolean = true,
        until: Int = 2400,
        isWin: Boolean = true,
    ): Advice? {
        val summary = MatchSummary("1", LEGION, isFinished, isWin, 0, deaths.size, 0, durationSeconds = 2400, goldPerMinute = 0, lastHits = 0, items = emptyList(), isComplete = false)
        val story = MatchStory(purchases, deaths.map { StoryDeath(600, null, 30, 0, it) }, isRadiant = true, isTurbo = isTurbo, isWhole = isWhole, until = until)
        return story.advice(summary, hero, FakeCatalog)
    }

    @Test
    fun `what was repeated most often`() {
        assertThat(advice(listOf(DeathCause.ALONE), listOf(DeathCause.GOLD_UNSPENT), emptyList(), listOf(DeathCause.GOLD_UNSPENT)))
            .isEqualTo(Advice.Deaths(DeathCause.GOLD_UNSPENT, times = 2, of = 4))
    }

    @Test
    fun `the more important one of the equal`() {
        val both = listOf(DeathCause.ENEMIES_MISSING, DeathCause.ALONE)
        assertThat(advice(both, both)).isEqualTo(Advice.Deaths(DeathCause.ENEMIES_MISSING, times = 2, of = 2))
    }

    @Test
    fun `once is not a habit`() {
        assertThat(advice(listOf(DeathCause.ALONE), listOf(DeathCause.LOW_HEALTH))).isNull()
        assertThat(advice()).isNull()
    }

    @Test
    fun `a lost match - once without the buyback is enough`() {
        val alone = listOf(DeathCause.ALONE)
        val spent = listOf(DeathCause.NO_BUYBACK)
        assertThat(advice(alone, alone, spent, isWin = false)).isEqualTo(Advice.Deaths(DeathCause.NO_BUYBACK, times = 1, of = 3))
        assertThat(advice(alone, alone, spent)).isEqualTo(Advice.Deaths(DeathCause.ALONE, times = 2, of = 3))
        assertThat(advice(spent)).isNull()
    }

    @Test
    fun `the first big item is late`() {
        val late = listOf(StoryPurchase("phase_boots", 20 * 60), StoryPurchase("blink", 16 * 60 + 30), StoryPurchase("assault", 50 * 60))
        assertThat(advice(purchases = late)).isEqualTo(Advice.Sooner(FakeCatalog.get("blink"), minute = 16, usual = 12))
        assertThat(advice(purchases = late, isTurbo = true)).isNull()
        assertThat(advice(listOf(DeathCause.ALONE), listOf(DeathCause.ALONE), purchases = late)).isInstanceOf(Advice.Deaths::class.java)
        assertThat(advice(purchases = listOf(StoryPurchase("blink", 15 * 60 + 59), StoryPurchase("assault", 50 * 60)))).isNull()
        assertThat(advice(purchases = listOf(StoryPurchase("blink", null), StoryPurchase("assault", 50 * 60)))).isNull()
    }

    @Test
    fun `half a match is not enough for advice`() {
        val alone = listOf(DeathCause.ALONE)
        assertThat(advice(alone, alone, isWhole = false)).isNull()
        // the app was closed and nobody knows how it went on
        assertThat(advice(alone, alone, isFinished = false)).isNull()
        assertThat(advice(alone, alone, until = 2280)).isNull()
        assertThat(advice(alone, alone, until = 2281)).isNotNull()
    }
}
