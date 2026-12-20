package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CandidatesTest {

    private val candidates = Candidates(FakeCatalog)

    private fun of(hero: String, vararg owned: String, state: GsiHero = GsiHero(), clock: Int = 0, isTurbo: Boolean = false) =
        candidates.of(FakeCatalog.hero(hero)!!, bag(*owned), state, clock, isTurbo).map(Item::valve)

    @Test
    fun `recommended from 900 gold in their order`() {
        assertThat(of(SNIPER)).containsExactly("ultimate_scepter", "phase_boots", "swift_blink").inOrder()
    }

    @Test
    fun `what was bought is never offered again, sold or not`() {
        assertThat(of(LEGION, "blade_mail")).doesNotContain("blade_mail")
        assertThat(of(LEGION)).doesNotContain("blade_mail")
    }

    @Test
    fun `a purchase that was undone is offered again`() {
        of(LEGION, "blade_mail")
        candidates.forget(setOf("blade_mail"))

        assertThat(of(LEGION)).contains("blade_mail")
    }

    @Test
    fun `new boots after the sold ones - something new first, then the same again`() {
        of(LEGION, "phase_boots")
        assertThat(of(LEGION)).doesNotContain("phase_boots")
        assertThat(of(LEGION, "boots")).contains("travel_boots")
        assertThat(of(LEGION, "boots")).doesNotContain("phase_boots")

        of(SNIPER, "phase_boots")
        assertThat(of(SNIPER, "boots")).contains("phase_boots")
    }

    @Test
    fun `an item inside a bought one is not needed`() {
        assertThat(of(LEGION, "swift_blink")).doesNotContain("blink")
    }

    @Test
    fun `second boots are not offered, plain boots are not in the way`() {
        assertThat(of(LEGION, "boots")).containsAtLeast("phase_boots", "travel_boots")
        assertThat(of(LEGION, "phase_boots")).doesNotContain("travel_boots")
        assertThat(of(SNIPER, "travel_boots")).doesNotContain("phase_boots")
    }

    @Test
    fun `scepter and shard are seen on the hero`() {
        assertThat(of(SNIPER, state = GsiHero(hasScepter = true))).doesNotContain("ultimate_scepter")
        assertThat(of(SNIPER, state = GsiHero(hasShard = true), clock = 900)).doesNotContain("aghanims_shard")
    }

    @Test
    fun `shard from 15 minutes, in Turbo from 7 and a half`() {
        assertThat(of(SNIPER, clock = 899)).doesNotContain("aghanims_shard")
        assertThat(of(SNIPER, clock = 900)).contains("aghanims_shard")
        assertThat(of(SNIPER, clock = 449, isTurbo = true)).doesNotContain("aghanims_shard")
        assertThat(of(SNIPER, clock = 450, isTurbo = true)).contains("aghanims_shard")
    }
}
