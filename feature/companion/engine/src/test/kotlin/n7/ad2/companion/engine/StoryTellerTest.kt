package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StoryTellerTest {

    private val teller = StoryTeller(FakeCatalog)
    private var now = 0L
    private var clock = 0
    private val story get() = checkNotNull(teller.tell())

    /** One more packet, [after] seconds later. */
    private fun send(after: Int = 1, packet: (Int) -> GsiPacket) {
        clock += after
        now += after * 1000L
        teller.add(packet(clock), now)
    }

    /** The hero of Radiant at the enemies' side of the river. */
    private fun fight(
        health: List<Int>,
        at: Point = FAR,
        gold: Int = 0,
        deaths: Int = 1,
        items: Map<String, GsiItem> = SCROLL,
        respawn: Int = 20,
        marks: (Int) -> List<GsiMark> = { listOf(ally(HOME)) },
        hero: (GsiHero) -> GsiHero = { it },
    ) {
        health.forEachIndexed { second, percent ->
            send { packet(it, gold, at, items, marks(second), player = { me -> me.copy(deaths = deaths - 1) }, hero = { me -> hero(me.copy(healthPercent = percent)) }) }
        }
        repeat(respawn) { send { packet(it, gold, at, items, player = { me -> me.copy(deaths = deaths) }, hero = { me -> me.dead(respawn) }) } }
        send { packet(it, gold, HOME, items, player = { me -> me.copy(deaths = deaths) }) }
    }

    private fun causes(index: Int = 0) = story.deaths[index].causes

    @Test
    fun `nothing was seen`() {
        assertThat(teller.tell()).isNull()
        teller.add(packet(map = { it.copy(state = "DOTA_GAMERULES_STATE_HERO_SELECTION") }), 0)
        assertThat(teller.tell()).isNull()
    }

    @Test
    fun `finished items with the time they came, once each`() {
        send { packet(it, items = slots("boots", "ogre_axe")) }
        send(after = 100) { packet(it, items = slots("phase_boots", "ogre_axe")) }
        send(after = 100) { packet(it, items = slots("phase_boots", "black_king_bar")) }
        send { packet(it, items = slots("phase_boots")) }
        send(after = 100) { packet(it, items = slots("phase_boots", "black_king_bar")) }

        assertThat(story.purchases).containsExactly(StoryPurchase("phase_boots", 101), StoryPurchase("black_king_bar", 201)).inOrder()
    }

    @Test
    fun `a mistake in the shop is not a purchase`() {
        send { packet(it, gold = 2400) }
        send { packet(it, gold = 50, items = SCROLL + slots("blade_mail")) }
        send { packet(it, gold = 2400) }
        assertThat(story.purchases).isEmpty()
    }

    @Test
    fun `the shard and the blessing go into the hero`() {
        send { packet(it, items = slots("ultimate_scepter"), hero = { me -> me.copy(hasScepter = true) }) }
        send(after = 100) { packet(it, items = slots("ultimate_scepter"), hero = { me -> me.copy(hasScepter = true, hasShard = true) }) }
        send(after = 100) { packet(it, items = SCROLL, hero = { me -> me.copy(hasScepter = true, hasShard = true) }) }
        assertThat(story.purchases.map { it.valve to it.at }).containsExactly("ultimate_scepter" to 1, "aghanims_shard" to 101, "ultimate_scepter_2" to 201).inOrder()
    }

    @Test
    fun `what was bought while the phone was away has no time`() {
        send(after = 900) { packet(it, items = slots("phase_boots")) }
        send(after = 5) { packet(it, items = slots("phase_boots", "blink")) }
        send(after = 200) { packet(it, items = slots("phase_boots", "blink", "blade_mail")) }
        assertThat(story.purchases.map(StoryPurchase::at)).containsExactly(null, 905, null).inOrder()
        assertThat(story.isWhole).isFalse()
    }

    @Test
    fun `a pause is not a gap`() {
        send { packet(it, map = { map -> map.copy(isPaused = true) }) }
        now += 600_000
        send { packet(it) }
        assertThat(story.isWhole).isTrue()
    }

    @Test
    fun `a death - when, where, for how long and with what gold before the fight`() {
        send(after = 100) { packet(it, gold = 300, at = FAR) }
        repeat(5) { second -> send { packet(it, gold = if (second < 3) 300 else 1500, at = FAR, hero = { me -> me.copy(healthPercent = 80 - second * 20) }) } }
        repeat(33) { send { packet(it, gold = 1500, at = FAR, player = { me -> me.copy(deaths = 1) }, hero = { me -> me.dead(33) }) } }
        send { packet(it, player = { me -> me.copy(deaths = 1) }) }

        val death = story.deaths.single()
        assertThat(death.copy(causes = emptyList())).isEqualTo(StoryDeath(106, MapShare(FAR.shareX, FAR.shareY), 33, 300, emptyList()))
    }

    @Test
    fun `Aegis is not a death, the end of the match ends the last one`() {
        send { packet(it) }
        repeat(5) { send { packet(it, hero = { me -> me.dead(5) }) } }
        send { packet(it) }
        assertThat(story.deaths).isEmpty()
        repeat(4) { send { packet(it, player = { me -> me.copy(deaths = 1) }, hero = { me -> me.dead(60) }) } }
        assertThat(story.deaths.single().seconds).isEqualTo(3)
    }

    @Test
    fun `alone over the river`() {
        fight(listOf(100, 100, 60, 20))
        fight(listOf(100, 100, 60, 20), deaths = 2, marks = { listOf(ally(FAR + 500f)) })
        fight(listOf(100, 100, 60, 20), deaths = 3, at = HOME)
        fight(listOf(100, 100, 60, 20), deaths = 4, hero = { it.copy(isSmoked = true) })
        // nothing is known about the team
        fight(listOf(100, 100, 60, 20), deaths = 5, marks = { emptyList() })
        // an invisible friend has another mark
        fight(listOf(100, 100, 60, 20), deaths = 6, marks = { listOf(ally(HOME), ally(FAR + 500f).copy(image = "minimap_heroinvis", unit = "npc_dota_hero_riki")) })

        assertThat(causes()).containsExactly(DeathCause.ALONE)
        assertThat(story.deaths.drop(1).map(StoryDeath::causes)).isEqualTo(List(5) { emptyList<DeathCause>() })
    }

    @Test
    fun `at the own creeps in a side lane it is not over the river`() {
        // between the first towers of the bottom lane
        fight(listOf(100, 100, 60, 20), at = Point(6260f, -3900f))
        assertThat(causes()).isEmpty()
    }

    @Test
    fun `three enemies were out of sight before the fight`() {
        val enemies = (1..3).map { GsiMark("minimap_enemyicon", 3, "npc_dota_hero_$it", 100f * it, 200f) }
        val killer = GsiMark("minimap_enemyicon", 3, "npc_dota_hero_2", FAR.x + 300f, FAR.y)
        // one friend near is not enough, the killer is seen only when it is too late
        fight(List(12) { 100 } + listOf(60, 20), marks = { second -> listOf(ally(FAR + 500f)) + if (second == 0) enemies else if (second > 11) listOf(killer) else emptyList() })
        assertThat(causes()).containsExactly(DeathCause.ENEMIES_MISSING)

        // the one who killed was in sight all the time, the others never came
        val known = GsiMark("minimap_enemyicon", 3, "npc_dota_hero_4", FAR.x + 300f, FAR.y)
        fight(List(12) { 100 } + listOf(60, 20), deaths = 2, marks = { second -> listOf(ally(FAR + 500f), known) + if (second == 0) enemies else emptyList() })
        assertThat(causes(1)).isEmpty()

        // two of them are in sight all the time
        fight(List(12) { 100 } + listOf(60, 20), deaths = 3, marks = { second -> listOf(ally(FAR + 500f)) + if (second == 0) enemies else enemies.take(2) })
        assertThat(causes(2)).isEmpty()
    }

    @Test
    fun `walked with almost no health`() {
        fight(List(14) { 25 }, at = HOME)
        assertThat(causes()).containsExactly(DeathCause.LOW_HEALTH)
        fight(List(6) { 100 } + List(6) { 30 }, at = HOME, deaths = 2)
        assertThat(causes(1)).isEmpty()
    }

    @Test
    fun `more gold than any part costs, the buyback is not counted`() {
        fight(listOf(100, 50), at = HOME, gold = 3500)
        fight(listOf(100, 50), at = HOME, gold = 3499, deaths = 2)
        fight(listOf(100, 50), at = HOME, gold = 4000, deaths = 3, hero = { it.copy(buybackCost = 1500) })
        assertThat(story.deaths.map { it.causes }).containsExactly(listOf(DeathCause.GOLD_UNSPENT), emptyList<DeathCause>(), emptyList<DeathCause>()).inOrder()
    }

    @Test
    fun `late in the match a purchase took the buyback and the death was long`() {
        fun spend(long: Boolean = true, hasCooldown: Boolean = false, deaths: Int = 1) {
            val cost = { me: GsiHero -> me.copy(buybackCost = 1000, buybackCooldown = if (hasCooldown) 300 else 0) }
            send { packet(it, 3000, HOME, hero = cost, player = { me -> me.copy(deaths = deaths - 1) }) }
            send { packet(it, 600, HOME, hero = cost, player = { me -> me.copy(deaths = deaths - 1) }) }
            fight(listOf(100, 50), at = HOME, gold = 600, respawn = if (long) 50 else 30, deaths = deaths, hero = cost)
        }
        clock = 2400
        spend()
        spend(long = false, deaths = 2)
        spend(hasCooldown = true, deaths = 3)
        assertThat(story.deaths.map { it.causes }).containsExactly(listOf(DeathCause.NO_BUYBACK), emptyList<DeathCause>(), emptyList<DeathCause>()).inOrder()
    }

    @Test
    fun `the gold that bought the buyback back is not a cause, nor is the gold kept for the buyback`() {
        val cost = { me: GsiHero -> me.copy(buybackCost = 1000) }
        clock = 2400
        // bought, given back, and later a little was spent
        send { packet(it, 3000, HOME, hero = cost) }
        send { packet(it, 600, HOME, hero = cost) }
        send { packet(it, 1100, HOME, hero = cost) }
        send { packet(it, 900, HOME, hero = cost) }
        fight(listOf(100, 50), at = HOME, gold = 900, respawn = 50, hero = cost)
        // 4550 is more than the buyback and the dearest part, but not with what a death takes
        val unreliable = { me: GsiPlayer -> me.copy(deaths = 1, reliableGold = 0, unreliableGold = 4550) }
        send { packet(it, 4550, HOME, hero = cost, player = unreliable) }
        fight(listOf(100, 50), at = HOME, gold = 4550, respawn = 50, deaths = 2, hero = cost)

        assertThat(story.deaths.map { it.causes }).containsExactly(emptyList<DeathCause>(), emptyList<DeathCause>())
    }

    @Test
    fun `before the late game, or long after the purchase, the buyback is not the cause`() {
        val cost = { me: GsiHero -> me.copy(buybackCost = 1000) }
        send { packet(it, 3000, HOME, hero = cost) }
        send { packet(it, 600, HOME, hero = cost) }
        fight(listOf(100, 50), at = HOME, gold = 600, respawn = 50, hero = cost)

        clock = 2400
        send { packet(it, 3000, HOME, hero = cost, player = { me -> me.copy(deaths = 1) }) }
        send { packet(it, 600, HOME, hero = cost, player = { me -> me.copy(deaths = 1) }) }
        repeat(121) { send { packet(it, 600, HOME, hero = cost, player = { me -> me.copy(deaths = 1) }) } }
        fight(listOf(100, 50), at = HOME, gold = 600, respawn = 50, deaths = 2, hero = cost)

        assertThat(story.deaths.map { it.causes }).containsExactly(emptyList<DeathCause>(), emptyList<DeathCause>())
    }

    @Test
    fun `Black King Bar was ready`() {
        val enemy = { _: Int -> listOf(ally(HOME + 100f), GsiMark("minimap_enemyicon", 3, "npc_dota_hero_1", HOME.x + 300f, HOME.y)) }
        fun bar(isReady: Boolean) = SCROLL + ("slot0" to GsiItem("item_black_king_bar", OWN_ID, isReady))
        val long = listOf(100, 80, 70, 60, 50, 40, 20)
        fight(long, at = HOME, items = bar(true), marks = enemy)
        fight(long, at = HOME, items = bar(false), marks = enemy, deaths = 2)
        fight(long, at = HOME, items = bar(true), marks = enemy, deaths = 3, hero = { if (it.healthPercent == 60) it.copy(isStunned = true) else it })
        fight(long, at = HOME, items = bar(true), marks = enemy, deaths = 4, hero = { it.copy(isMagicImmune = true) })
        // killed by the creeps
        fight(long, at = HOME, items = bar(true), deaths = 5)
        // a taunt is not in the packets and may be that long
        fight(long.drop(2), at = HOME, items = bar(true), marks = enemy, deaths = 6)
        assertThat(causes()).containsExactly(DeathCause.BAR_UNUSED)
        assertThat(story.deaths.drop(1).map { it.causes }).isEqualTo(List(5) { emptyList<DeathCause>() })
    }

    @Test
    fun `the side and the mode`() {
        send { packet(it) }
        assertThat(story.run { Triple(isRadiant, isTurbo, until) }).isEqualTo(Triple(true, false, 1))
        send { packet(it, towerHealth = 1500) }
        assertThat(story.isTurbo).isTrue()
    }

    private operator fun Point.plus(distance: Float) = Point(x + distance, y)

    private companion object {
        val HOME = Point(-5000f, -500f)
        val FAR = Point(3000f, 2000f)
    }
}
