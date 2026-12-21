package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CandidatesTest {

    private val candidates = Candidates(FakeCatalog)

    private fun of(hero: String, vararg owned: String, state: GsiHero = GsiHero(), clock: Int = 0, isTurbo: Boolean = false) =
        candidates.of(FakeCatalog.hero(hero)!!, bag(*owned), state, clock, isTurbo).map(Item::valve)

    @Test
    fun `a build from 900 gold in its order`() {
        assertThat(of(SNIPER)).containsExactly("ultimate_scepter", "phase_boots", "swift_blink").inOrder()
    }

    private fun next(now: List<String>, before: List<String> = emptyList(), owned: List<String> = emptyList(), enemies: Set<String> = emptySet()) =
        Candidates(FakeCatalog).of(
            hero = FakeCatalog.hero(LEGION)!!.copy(builds = Builds(now.map { it.split(" ") }, before.map { it.split(" ") })),
            owned = bag(*owned.toTypedArray()),
            state = GsiHero(),
            clock = 0,
            isTurbo = false,
            enemies = enemies,
        ).map(Item::valve)

    @Test
    fun `most of the builds say what is the next`() {
        val builds = listOf("phase_boots blink assault", "phase_boots blade_mail", "phase_boots blade_mail assault")
        assertThat(next(builds)).containsExactly("phase_boots", "blade_mail", "assault", "blink").inOrder()
    }

    @Test
    fun `builds that look like the one of the player are stronger`() {
        val fighter = "phase_boots blink assault"
        val helper = "travel_boots lotus heavens_halberd"
        val builds = listOf(fighter, fighter, fighter, fighter, helper)
        assertThat(next(builds).first()).isEqualTo("phase_boots")
        assertThat(next(builds, owned = listOf("travel_boots")).first()).isEqualTo("lotus")
        // a part of the next item says nothing yet
        assertThat(next(builds, owned = listOf("ogre_axe")).first()).isEqualTo("phase_boots")
        // a smaller item inside a build is a step on the way to it
        assertThat(next(listOf(helper, helper, "ultimate_scepter_2 assault"), owned = listOf("ultimate_scepter")).first()).isEqualTo("ultimate_scepter_2")
    }

    @Test
    fun `what the player has passed over is not offered for the whole match`() {
        val builds = listOf("phase_boots blade_mail blink assault", "phase_boots blade_mail blink lotus", "phase_boots blade_mail desolator blink assault")
        assertThat(next(builds, owned = listOf("phase_boots")).first()).isEqualTo("blade_mail")
        assertThat(next(builds, owned = listOf("phase_boots", "blink"))).containsExactly("assault", "lotus", "blade_mail", "desolator").inOrder()
        // inside of something bigger it was bought too
        assertThat(next(builds, owned = listOf("phase_boots", "swift_blink")).first()).isEqualTo("assault")
    }

    @Test
    fun `a fresh build is worth several old ones`() {
        val old = List(5) { "blink" }
        assertThat(next(now = listOf("blade_mail"), before = old).first()).isEqualTo("blade_mail")
        assertThat(next(now = emptyList(), before = old)).containsExactly("blink")
    }

    @Test
    fun `an item against the enemies goes up`() {
        val builds = listOf("blink", "blink", "heavens_halberd")
        assertThat(next(builds).first()).isEqualTo("blink")
        assertThat(next(builds, enemies = setOf("npc_dota_hero_1")).first()).isEqualTo("heavens_halberd")
        assertThat(next(builds, enemies = setOf("npc_dota_hero_2")).first()).isEqualTo("blink")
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
    fun `an eaten blessing is not offered again`() {
        val hero = FakeCatalog.hero(SNIPER)!!.copy(builds = Builds(listOf(listOf("ultimate_scepter", "ultimate_scepter_2", "blink"))))
        fun wanted(hasScepter: Boolean, vararg owned: String) = candidates.of(hero, bag(*owned), GsiHero(hasScepter = hasScepter), 0, false).map(Item::valve)
        assertThat(wanted(true, "ultimate_scepter")).containsExactly("ultimate_scepter_2", "blink").inOrder()
        assertThat(wanted(true)).containsExactly("blink")
    }

    @Test
    fun `a small item does not jump over everything to its late upgrade`() {
        val builds = listOf("phase_boots blink black_king_bar assault swift_blink", "phase_boots blink black_king_bar swift_blink", "phase_boots black_king_bar assault swift_blink")
        assertThat(next(builds, owned = listOf("phase_boots", "blink")).first()).isEqualTo("black_king_bar")
    }

    @Test
    fun `after an undone purchase the smaller items inside it are offered too`() {
        val builds = listOf("blink swift_blink assault")
        val candidates = Candidates(FakeCatalog)
        val hero = FakeCatalog.hero(LEGION)!!.copy(builds = Builds(builds.map { it.split(" ") }))
        candidates.of(hero, bag("swift_blink"), GsiHero(), 0, false)
        candidates.forget(setOf("swift_blink"))
        assertThat(candidates.of(hero, emptyMap(), GsiHero(), 0, false).map(Item::valve)).containsExactly("blink", "swift_blink", "assault").inOrder()
    }

    @Test
    fun `shard from 15 minutes, in Turbo from 7 and a half`() {
        assertThat(of(SNIPER, clock = 899)).doesNotContain("aghanims_shard")
        assertThat(of(SNIPER, clock = 900)).contains("aghanims_shard")
        assertThat(of(SNIPER, clock = 449, isTurbo = true)).doesNotContain("aghanims_shard")
        assertThat(of(SNIPER, clock = 450, isTurbo = true)).contains("aghanims_shard")
    }
}
