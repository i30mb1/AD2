package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RuneCallerTest {

    private val caller = RuneCaller(PLACES)
    private val near = Point(-2600f, 1100f)
    private val away = Point(-5000f, 1100f)

    private fun spot(clock: Int, hero: Point = near, health: Int = 100, allies: List<Point> = emptyList()) = caller.spotFor(clock, hero, health, allies)

    @Test
    fun `5 to 15 seconds before a power rune`() {
        assertThat(spot(344)).isNull()
        assertThat(spot(345)).isEqualTo(RuneSpot.TOP)
        assertThat(spot(355)).isEqualTo(RuneSpot.TOP)
        assertThat(spot(356)).isNull()
    }

    @Test
    fun `never about water`() {
        assertThat(spot(110)).isNull()
        assertThat(spot(230)).isNull()
    }

    @Test
    fun `the nearer spot, only when the hero can make it`() {
        assertThat(spot(350, Point(1000f, -2000f))).isEqualTo(RuneSpot.BOTTOM)
        assertThat(spot(350, Point(-5200f, 1100f))).isNull()
    }

    @Test
    fun `not at 40 percent of health and below`() {
        assertThat(spot(350, health = 40)).isNull()
        assertThat(spot(350, health = 41)).isEqualTo(RuneSpot.TOP)
    }

    @Test
    fun `not when an ally is closer to this spot`() {
        assertThat(spot(350, allies = listOf(Point(-1700f, 1100f)))).isNull()
        assertThat(spot(350, allies = listOf(Point(1200f, -1300f)))).isEqualTo(RuneSpot.TOP)
    }

    @Test
    fun `once for a rune`() {
        caller.onCalled(350)

        assertThat(spot(351)).isNull()
        assertThat(spot(470)).isEqualTo(RuneSpot.TOP)
    }

    private fun call(clock: Int, hero: Point?) {
        caller.onCalled(clock)
        caller.look(clock + 11, hero)
    }

    @Test
    fun `two ignored calls in a row are the last ones`() {
        call(350, away)
        assertThat(spot(470)).isNotNull()
        call(470, away)
        assertThat(spot(590)).isNull()
    }

    @Test
    fun `a visit to either spot starts the count again`() {
        call(350, away)
        call(470, Point(1200f, -1300f))
        call(590, away)

        assertThat(spot(710)).isNotNull()
    }

    @Test
    fun `a rune whose moment was not seen is not an ignored call`() {
        call(350, away)
        call(470, null)
        caller.onCalled(590)
        caller.look(640, away)

        assertThat(spot(710)).isNotNull()
    }
}
