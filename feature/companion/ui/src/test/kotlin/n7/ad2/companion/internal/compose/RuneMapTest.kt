package n7.ad2.companion.internal.compose

import com.google.common.truth.Truth.assertThat
import n7.ad2.companion.engine.RuneSpot
import n7.ad2.companion.engine.Signal
import org.junit.Test

class RuneMapTest {

    private fun hero(x: Float, y: Float) = heroOnMap(Signal.Rune(1, RuneSpot.BOTTOM, 12, x, y))

    @Test
    fun `the hero on a rune stands where the rune is drawn`() {
        val top = hero(.4085f, .438f)
        assertThat(top.x).isWithin(1f).of(66f)
        assertThat(top.y).isWithin(1f).of(76f)

        val bottom = hero(.566f, .568f)
        assertThat(bottom.x).isWithin(1f).of(142f)
        assertThat(bottom.y).isWithin(1f).of(130f)
    }

    @Test
    fun `the hero in a far corner stays on the picture`() {
        assertThat(hero(0f, 1f).x).isEqualTo(30f)
        assertThat(hero(0f, 1f).y).isEqualTo(170f)
    }
}
