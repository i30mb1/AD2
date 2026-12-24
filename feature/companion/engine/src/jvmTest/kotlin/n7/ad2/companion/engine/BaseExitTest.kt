package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BaseExitTest {

    private val exit = BaseExit()

    @Test
    fun `leaving is being near the circle after being in it`() {
        assertThat(exit.isLeaving(1400f)).isFalse()
        assertThat(exit.isLeaving(1600f)).isTrue()
        assertThat(exit.isLeaving(2500f)).isTrue()
        assertThat(exit.isLeaving(4000f)).isFalse()
        assertThat(exit.isLeaving(2500f)).isFalse()
    }

    @Test
    fun `coming home is not leaving`() {
        listOf(5000f, 2000f, 1000f).forEach { assertThat(exit.isLeaving(it)).isFalse() }
    }

    @Test
    fun `a teleport from the base is not leaving`() {
        exit.isLeaving(100f)
        assertThat(exit.isLeaving(9000f)).isFalse()
    }

    @Test
    fun `once for one way out`() {
        exit.isLeaving(100f)
        assertThat(exit.isLeaving(1600f)).isTrue()
        exit.onCalled()
        assertThat(exit.isLeaving(1700f)).isFalse()
        exit.isLeaving(100f)
        assertThat(exit.isLeaving(1700f)).isTrue()
    }
}
