package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class DotaMapTest {

    @Test
    fun `both runes lie in the river`() {
        listOf(dotaMap.runeTop, dotaMap.runeBottom).forEach { assertThat(abs(it.x + it.y)).isLessThan(1500) }
    }

    @Test
    fun `the top rune is up and to the left of the bottom one`() {
        assertThat(dotaMap.runeTop.x).isLessThan(dotaMap.runeBottom.x)
        assertThat(dotaMap.runeTop.y).isGreaterThan(dotaMap.runeBottom.y)
    }

    @Test
    fun `the fountains are in the corners of their teams`() {
        assertThat(dotaMap.fountainRadiant.run { x < -7000 && y < -6000 }).isTrue()
        assertThat(dotaMap.fountainDire.run { x > 7000 && y > 6000 }).isTrue()
    }
}
