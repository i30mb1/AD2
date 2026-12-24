package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SignalGateTest {

    private val gate = SignalGate()
    private val healthy = GsiHero(isAlive = true, healthPercent = 100)
    private var now = 0L

    private fun see(after: Int = 1, isGap: Boolean = false, isPaused: Boolean = false, hero: GsiHero = healthy): Boolean {
        now += after * 1000L
        gate.update(hero, isGap, isPaused, now)
        return gate.isOpen(now)
    }

    private fun calm() {
        see(isGap = true)
        repeat(10) { see() }
    }

    @Test
    fun `closed for 10 seconds after a gap`() {
        assertThat(see(isGap = true)).isFalse()
        assertThat(see(after = 9)).isFalse()
        assertThat(see()).isTrue()
    }

    @Test
    fun `closed in a pause and for 3 seconds after it`() {
        calm()
        assertThat(see(isPaused = true)).isFalse()
        assertThat(see(after = 100)).isFalse()
        assertThat(see(after = 2)).isFalse()
        assertThat(see()).isTrue()
    }

    @Test
    fun `closed while the hero is dead`() {
        calm()
        assertThat(see(hero = GsiHero(isAlive = false))).isFalse()
    }

    @Test
    fun `closed for 5 seconds after a loss of 10 percent of health`() {
        calm()
        assertThat(see(hero = healthy.copy(healthPercent = 91))).isTrue()
        assertThat(see(hero = healthy.copy(healthPercent = 90))).isFalse()
        assertThat(see(after = 4, hero = healthy.copy(healthPercent = 99))).isFalse()
        assertThat(see(after = 3, hero = healthy.copy(healthPercent = 99))).isTrue()
    }

    @Test
    fun `closed for 5 seconds after the hero was disabled`() {
        calm()
        listOf(healthy.copy(isStunned = true), healthy.copy(isSilenced = true), healthy.copy(isHexed = true), healthy.copy(isDisarmed = true)).forEach {
            assertThat(see(hero = it)).isFalse()
            assertThat(see(after = 5)).isFalse()
            assertThat(see()).isTrue()
        }
    }

    @Test
    fun `closed under Smoke of Deceit - the team is sneaking up`() {
        calm()
        assertThat(see(hero = healthy.copy(isSmoked = true))).isFalse()
        assertThat(see(after = 30, hero = healthy.copy(isSmoked = true))).isFalse()
        assertThat(see()).isTrue()
    }

    @Test
    fun `one signal in a minute`() {
        calm()
        gate.use(now)
        assertThat(see(after = 59)).isFalse()
        assertThat(see()).isTrue()
    }
}
