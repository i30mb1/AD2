package n7.ad2.hero.page.internal.guides

import org.junit.Assert.assertEquals
import org.junit.Test

/** Winrate by rank is drawn around 50%: above it the hero wins more than it loses, below it loses more. */
class RankBarsTest {

    @Test
    fun `a rank above 50 stands on the line, a rank below hangs under it`() {
        val bars = rankBars(listOf(51.6, 49.9, 50.0))

        assertEquals(listOf(true, false, true), bars.map { it.isAbove })
    }

    @Test
    fun `the farthest rank takes the whole height, the others their share of it`() {
        val bars = rankBars(listOf(52.0, 49.0, 50.5))

        assertEquals(listOf(1f, 0.5f, 0.25f), bars.map { it.fraction })
    }

    @Test
    fun `ranks that are all exactly 50 have no bars instead of a division by zero`() {
        assertEquals(listOf(0f, 0f), rankBars(listOf(50.0, 50.0)).map { it.fraction })
    }

    @Test
    fun `a winrate written as text is above even from 50 percent, a text without a number is not`() {
        assertEquals(listOf(true, true, false, false), listOf("50.0%", "52.4%", "47.9%", "—").map(::isAboveEven))
    }
}
