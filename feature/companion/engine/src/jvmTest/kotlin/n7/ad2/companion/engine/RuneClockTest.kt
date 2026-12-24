package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import n7.ad2.companion.engine.RuneTimer.Kind.POWER
import n7.ad2.companion.engine.RuneTimer.Kind.WATER
import org.junit.Test

class RuneClockTest {

    private val far = Point(-7000f, -6000f)

    private fun at(seconds: Int, hero: Point? = far) = runeTimer(seconds, hero, PLACES)

    @Test
    fun `nothing before the horn`() {
        assertThat(at(-1)).isNull()
    }

    @Test
    fun `water at 2 and 4 minutes, then power every two minutes`() {
        assertThat(at(0)).isEqualTo(RuneTimer(WATER, 120))
        assertThat(at(119)).isEqualTo(RuneTimer(WATER, 1))
        assertThat(at(130)).isEqualTo(RuneTimer(WATER, 110))
        assertThat(at(239)).isEqualTo(RuneTimer(WATER, 1))
        assertThat(at(250)).isEqualTo(RuneTimer(POWER, 110))
        assertThat(at(370)).isEqualTo(RuneTimer(POWER, 110))
        assertThat(at(3010)).isEqualTo(RuneTimer(POWER, 110))
    }

    @Test
    fun `zero stays for ten seconds after the rune is there`() {
        assertThat(at(120)).isEqualTo(RuneTimer(WATER, 0))
        assertThat(at(129)).isEqualTo(RuneTimer(WATER, 0))
        assertThat(at(249)).isEqualTo(RuneTimer(WATER, 0))
        assertThat(at(369)).isEqualTo(RuneTimer(POWER, 0, isFar = true))
    }

    @Test
    fun `a power rune is far when the hero can not make it, from 40 seconds on`() {
        assertThat(at(319)?.isFar).isFalse()
        assertThat(at(320)?.isFar).isTrue()
        assertThat(at(350, Point(-5000f, 1100f))?.isFar).isFalse()
        assertThat(at(351, Point(-5000f, 1100f))?.isFar).isTrue()
        assertThat(at(330, Point(-5200f, 1100f))?.isFar).isTrue()
    }

    @Test
    fun `the nearer of the two spots counts`() {
        assertThat(at(350, Point(1500f, -1500f))?.isFar).isFalse()
    }

    @Test
    fun `a hero at the spot is near in the last seconds and while zero stays`() {
        assertThat(at(359, Point(-1000f, 1100f))?.isFar).isFalse()
        assertThat(at(365, Point(-1000f, 1100f))?.isFar).isFalse()
        assertThat(at(365, Point(-4000f, 1100f))?.isFar).isTrue()
    }

    @Test
    fun `without the place of the hero nothing is called far`() {
        assertThat(at(350, null)?.isFar).isFalse()
    }
}
