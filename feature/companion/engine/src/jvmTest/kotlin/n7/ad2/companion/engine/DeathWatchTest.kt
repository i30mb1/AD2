package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeathWatchTest {

    private val watch = DeathWatch()
    private val alive = GsiHero(isAlive = true)

    @Test
    fun `a death is counted from the second packet`() {
        watch.update(alive, 0)
        assertThat(watch.update(alive.dead(44), 1)).isNull()
        assertThat(watch.update(alive.dead(43), 1)).isEqualTo(Death(43, isShort = false))
    }

    @Test
    fun `without a new death on the score it is Aegis`() {
        watch.update(alive, 2)
        assertThat(watch.update(alive.dead(5), 2)).isNull()
        assertThat(watch.update(alive.dead(4), 2)).isNull()
        assertThat(watch.update(alive, 2)).isNull()
    }

    @Test
    fun `less than 40 seconds from the start is short, a long one stays long to the end`() {
        watch.update(alive, 0)
        watch.update(alive.dead(39), 1)
        assertThat(watch.update(alive.dead(38), 1)).isEqualTo(Death(38, isShort = true))
        watch.update(alive, 1)
        watch.update(alive.dead(40), 2)
        assertThat(watch.update(alive.dead(12), 2)).isEqualTo(Death(12, isShort = false))
    }

    @Test
    fun `the time may come one packet later than the death`() {
        watch.update(alive, 0)
        watch.update(alive.dead(0), 0)
        assertThat(watch.update(alive.dead(60), 1)).isEqualTo(Death(60, isShort = false))
    }

    @Test
    fun `buyback ends it at once`() {
        watch.update(alive, 0)
        watch.update(alive.dead(50), 1)
        watch.update(alive.dead(49), 1)
        assertThat(watch.update(alive, 1)).isNull()
    }

    @Test
    fun `opened while dead`() {
        assertThat(watch.update(alive.dead(50), 3)).isNull()
        assertThat(watch.update(alive.dead(49), 3)).isEqualTo(Death(49, isShort = false))
    }
}
