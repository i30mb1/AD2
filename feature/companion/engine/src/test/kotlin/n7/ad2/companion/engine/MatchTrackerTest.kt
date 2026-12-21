package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MatchTrackerTest {

    private val tracker = MatchTracker(FakeCatalog, PLACES)
    private var now = 1_000_000L

    private fun send(packet: GsiPacket, after: Int = 1): LiveState {
        now += after * 1000L
        return tracker.onPacket(packet, now)
    }

    private fun tick(after: Int): LiveState {
        now += after
        return tracker.onTick(now)
    }

    /** The phone was there from the horn and for long enough, the gate of signals is open. */
    private fun play(packet: GsiPacket = packet(clock = 10)): LiveState {
        send(packet(clock = 0, at = packet.hero!!.place!!))
        return (0..10).map { send(packet) }.last()
    }

    private val goal get() = tracker.state.match?.plate as Plate.Goal

    // link

    @Test
    fun `silent until the first packet`() {
        assertThat(tracker.state).isEqualTo(LiveState())
        assertThat(tick(100_000)).isEqualTo(LiveState())
    }

    @Test
    fun `the menu is not a match and is never lost`() {
        assertThat(send(MENU)).isEqualTo(LiveState(Link.IDLE))
        assertThat(tick(100_000)).isEqualTo(LiveState(Link.IDLE))
    }

    @Test
    fun `a silent match fades after 5 seconds, is lost after 20 and comes back`() {
        assertThat(play().link).isEqualTo(Link.LIVE)
        assertThat(tick(5_000).link).isEqualTo(Link.LIVE)
        assertThat(tick(1).link).isEqualTo(Link.FADING)
        assertThat(tick(14_999).link).isEqualTo(Link.FADING)
        assertThat(tick(1).link).isEqualTo(Link.LOST)
        assertThat(send(packet(clock = 40)).link).isEqualTo(Link.LIVE)
    }

    @Test
    fun `in a pause Dota writes seldom, it is not a loss`() {
        play(packet(clock = 10, map = { it.copy(isPaused = true) }))

        assertThat(tick(30_000).link).isEqualTo(Link.LIVE)
        assertThat(tick(10_001).link).isEqualTo(Link.LOST)
    }

    // whose game it is

    @Test
    fun `only the own game on the usual map is a match`() {
        listOf(
            packet(player = { it.copy(activity = "menu") }),
            packet(map = { it.copy(name = "overthrow") }),
            packet(map = { it.copy(customGame = "\\custom") }),
            packet().copy(isWatching = true),
            packet().copy(map = null),
            packet().copy(player = null),
        ).forEach { assertThat(send(it)).isEqualTo(LiveState(Link.IDLE)) }
    }

    // the place to check the phone right after connecting
    @Test
    fun `trying a hero is a match that leaves nothing`() {
        for (name in listOf("hero_demo_main", "hero_demo_winter")) {
            val demo = packet(clock = 10, map = { it.copy(name = name, matchId = "0", customGame = "hero_demo") })
            assertThat(send(demo).match?.hero).isNotNull()
            assertThat(tracker.state.summary).isNull()
        }
    }

    @Test
    fun `a free point is told about before the horn and in the match`() {
        val abilities = mapOf("odds" to 0, "press" to 0, "courage" to 0, "duel" to 0)
        val start = packet(clock = -30, map = { it.copy(state = "DOTA_GAMERULES_STATE_PRE_GAME") }, hero = { it.copy(level = 1) })
        assertThat(send(start.copy(abilities = abilities)).match?.skill).isEqualTo(Skill.Ability("press", "Press the Attack"))
        assertThat(send(start.copy(abilities = abilities + ("press" to 1))).match?.skill).isNull()
    }

    @Test
    fun `broken sections do not stop it`() {
        play()
        assertThat(send(packet(clock = 20).copy(hero = null, items = null, buildings = emptyMap())).match?.clock).isEqualTo(20)
        assertThat(send(packet(clock = 21, map = { GsiMap(name = "start") })).link).isEqualTo(Link.LIVE)
    }

    // phases

    @Test
    fun `while heroes are picked there is a hero and no clock`() {
        val match = send(packet(clock = -28, map = strategy)).match

        assertThat(match).isEqualTo(LiveMatch(Phase.PICK, FakeCatalog.hero(LEGION), clock = null))
    }

    // what to buy before the horn

    private val strategy = { map: GsiMap -> map.copy(state = "DOTA_GAMERULES_STATE_STRATEGY_TIME") }

    private fun startPlate(vararg owned: String) = Plate.Start(
        items = listOf("circlet" to 1, "tango" to 1, "branches" to 2).map { (valve, count) -> StartItem(FakeCatalog.get(valve), count, valve in owned) },
        cost = 355,
    )

    @Test
    fun `the first shopping is on the screen until it is done, then comes the question`() {
        val rich = packet(clock = -60, gold = 600, items = emptyMap())
        assertThat(send(packet(clock = -28, gold = 600, map = strategy)).match?.plate).isEqualTo(startPlate())
        assertThat(send(rich).match?.plate).isEqualTo(startPlate())
        assertThat(send(rich.copy(items = slots("tango", "branches"))).match?.plate).isEqualTo(startPlate("tango"))

        val bought = send(packet(clock = -50, gold = 245, items = slots("tango", "branches", "circlet", "branches")))
        assertThat(bought.match?.plate).isInstanceOf(Plate.Question::class.java)
    }

    @Test
    fun `who has bought something else is not asked to buy any more`() {
        assertThat(send(packet(clock = -60, gold = 50, items = emptyMap())).match?.plate).isInstanceOf(Plate.Question::class.java)
        assertThat(send(packet(clock = -55, gold = 200, items = slots("boots"))).match?.plate).isInstanceOf(Plate.Question::class.java)
        // the shopping is over with the horn
        assertThat(send(packet(clock = 1, gold = 600, items = emptyMap())).match?.plate).isInstanceOf(Plate.Goal::class.java)
    }

    @Test
    fun `a hero with nothing to advise has only the picture while heroes are picked`() {
        val match = send(packet(clock = -28, gold = 600, map = strategy, hero = { it.copy(name = SNIPER) })).match
        assertThat(match).isEqualTo(LiveMatch(Phase.PICK, FakeCatalog.hero(SNIPER), clock = null))
    }

    // the free item of the jungle

    private fun neutral(clock: Int, item: String?, at: Point = PLACES.fountainRadiant) =
        send(packet(clock = clock, at = at, items = SCROLL + ("neutral0" to GsiItem(item?.let { "item_$it" } ?: "empty")))).match?.craft

    @Test
    fun `an empty place for the free item is told about at the fountain when it could have been made`() {
        assertThat(neutral(clock = 200, item = null)).isNull()
        assertThat(neutral(clock = 400, item = null)).isEqualTo(Craft.FIRST)
        assertThat(neutral(clock = 401, item = "first_tier")).isNull()
        assertThat(neutral(clock = 1000, item = "first_tier")).isNull()
        assertThat(neutral(clock = 1200, item = "first_tier")).isEqualTo(Craft.BETTER)
        assertThat(neutral(clock = 1200, item = "second_tier")).isNull()
        // a new thing of the patch is not called old
        assertThat(neutral(clock = 1200, item = "nobody_knows")).isNull()
    }

    @Test
    fun `far from home it is said seldom, and not at all when Dota does not send the place`() {
        val lane = Point(-5000f, -500f)
        assertThat(neutral(clock = 545, item = null, at = lane)).isEqualTo(Craft.FIRST)
        assertThat(neutral(clock = 600, item = null, at = lane)).isNull()
        assertThat(send(packet(clock = 725, at = PLACES.fountainRadiant)).match?.craft).isNull()
    }

    // who plays against

    @Test
    fun `enemies come to the screen and time without them goes on between packets`() {
        val seen = GsiMark("minimap_enemyicon", 3, SNIPER, 100f, 200f)
        assertThat(play(packet(clock = 10, minimap = listOf(seen))).match?.enemies).containsExactly(Enemy(FakeCatalog.hero(SNIPER)!!, 0, shareOf(100f, 200f)))

        send(packet(clock = 17))
        assertThat(tick(1000).match?.enemies).containsExactly(Enemy(FakeCatalog.hero(SNIPER)!!, 8))
    }

    @Test
    fun `the ultimate of an enemy is counted from a tap`() {
        play(packet(clock = 10, minimap = listOf(GsiMark("minimap_enemyicon", 3, "npc_dota_hero_1", 100f, 200f))))
        assertThat(tracker.markUltimate("npc_dota_hero_1", now).match?.enemies?.single()?.ultimate).isEqualTo(100)
        assertThat(tick(1000).match?.enemies?.single()?.ultimate).isEqualTo(99)
    }

    @Test
    fun `a tap while the packets are late is counted from its own moment`() {
        val seen = listOf(GsiMark("minimap_enemyicon", 3, "npc_dota_hero_1", 100f, 200f))
        play(packet(clock = 10, minimap = seen))
        now += 15_000
        assertThat(tracker.markUltimate("npc_dota_hero_1", now).match?.enemies?.single()?.ultimate).isEqualTo(100)
        assertThat(send(packet(clock = 27, minimap = seen), after = 2).match?.enemies?.single()?.ultimate).isEqualTo(98)
    }

    // things that are not with the hero

    private fun lies(clock: Int, vararg items: Pair<String, String>, alive: Boolean = true): Forgotten? {
        val slots = (0..8).associate { "slot$it" to GsiItem("empty") } + (0..5).associate { "stash$it" to GsiItem("empty") }
        return send(packet(clock = clock, items = SCROLL + slots + items.associate { (slot, name) -> slot to GsiItem("item_$name") }, hero = { it.copy(isAlive = alive) })).match?.forgotten
    }

    @Test
    fun `a thing that stays at the base is told about in 45 seconds`() {
        assertThat(lies(100, "stash0" to "circlet", "stash1" to "ogre_axe")).isNull()
        assertThat(lies(144, "stash0" to "circlet", "stash1" to "ogre_axe")).isNull()
        assertThat(lies(145, "stash0" to "circlet", "stash1" to "ogre_axe")).isEqualTo(Forgotten(FakeCatalog.get("ogre_axe"), isInBackpack = false))
        assertThat(lies(146, "stash1" to "ogre_axe", alive = false)).isNull()
        assertThat(lies(147)).isNull()
        assertThat(lies(150, "stash1" to "ogre_axe")).isNull()
    }

    @Test
    fun `a cheap thing at the base, and one that has nowhere to go, are left alone`() {
        lies(100, "stash0" to "circlet")
        assertThat(lies(200, "stash0" to "circlet")).isNull()

        val full = (0..8).map { "slot$it" to "circlet" }.toTypedArray()
        lies(300, "stash0" to "ogre_axe", *full)
        assertThat(lies(400, "stash0" to "ogre_axe", *full)).isNull()
    }

    @Test
    fun `a finished item in the backpack beside a free place`() {
        assertThat(lies(100, "slot6" to "blade_mail")).isNull()
        assertThat(lies(110, "slot6" to "blade_mail")).isEqualTo(Forgotten(FakeCatalog.get("blade_mail"), isInBackpack = true))
        // a part does nothing there anyway
        assertThat(lies(150, "slot6" to "ogre_axe")).isNull()
        assertThat(lies(170, "slot6" to "ogre_axe")).isNull()
        val six = (0..5).map { "slot$it" to "circlet" }.toTypedArray()
        lies(200, "slot6" to "blade_mail", *six)
        assertThat(lies(250, "slot6" to "blade_mail", *six)).isNull()
    }

    @Test
    fun `a recipe at the base is told about too`() {
        lies(100, "stash0" to "recipe_black_king_bar", "stash1" to "ogre_axe")
        assertThat(lies(150, "stash0" to "recipe_black_king_bar", "stash1" to "ogre_axe"))
            .isEqualTo(Forgotten(FakeCatalog.get("black_king_bar"), isInBackpack = false, isRecipe = true))
        lies(200, "stash0" to "recipe_buckler")
        assertThat(lies(300, "stash0" to "recipe_buckler")).isNull()
    }

    @Test
    fun `a thing of an ally in the backpack is not the player's`() {
        val items = SCROLL + (0..5).associate { "slot$it" to GsiItem("empty") } + ("slot6" to GsiItem("item_blade_mail", OWN_ID + 1))
        send(packet(clock = 100, items = items))
        assertThat(send(packet(clock = 200, items = items)).match?.forgotten).isNull()
    }

    @Test
    fun `the shard needs no place, it is worth building with six items`() {
        val six = slots("bracer", "ultimate_scepter", "phase_boots", "swift_blink", "assault", "desolator", "lotus")
        val state = play(packet(clock = 1000, items = SCROLL + six, hero = { it.copy(name = SNIPER) }))
        assertThat(state.match?.options?.map(Item::valve)).containsExactly("aghanims_shard")
    }

    @Test
    fun `it is said which enemy an item is bought against, the one it is for most of all`() {
        fun seen(number: Int) = GsiMark("minimap_enemyicon", 3, "npc_dota_hero_$number", 100f, 200f)

        assertThat(play(packet(clock = 10, minimap = listOf(seen(2)))).match?.against).containsExactly("heavens_halberd", FakeCatalog.hero("npc_dota_hero_2"))
        assertThat(play(packet(clock = 20, minimap = listOf(seen(2), seen(1), seen(3)))).match?.against)
            .containsExactly("heavens_halberd", FakeCatalog.hero("npc_dota_hero_1"))
    }

    private fun shareOf(x: Float, y: Float) = Point(x, y).let { MapShare(it.shareX, it.shareY) }

    @Test
    fun `before the horn it asks what to build and the first is taken at zero`() {
        val start = send(packet(clock = -60)).match

        assertThat(start).isEqualTo(
            LiveMatch(
                phase = Phase.START,
                hero = FakeCatalog.hero(LEGION),
                clock = -60,
                plate = Plate.Question(FakeCatalog.all("phase_boots", "blink", "blade_mail"), null),
                options = FakeCatalog.hero(LEGION)!!.builds.now.first().map(FakeCatalog::get),
            ),
        )
        send(packet(clock = 0))
        assertThat(goal.item.valve).isEqualTo("phase_boots")
    }

    @Test
    fun `an answer is on the screen at once`() {
        send(packet(clock = -60, gold = 600))
        val state = tracker.pickGoal("blade_mail", now)

        assertThat((state.match?.plate as Plate.Goal).item.valve).isEqualTo("blade_mail")
        assertThat(tracker.state).isEqualTo(state)
    }

    @Test
    fun `a pick of an unknown thing or without a match changes nothing`() {
        assertThat(tracker.pickGoal("blink", now)).isEqualTo(LiveState())
        val state = play()
        assertThat(tracker.pickGoal("nobody_knows", now)).isEqualTo(state)
    }

    // time

    @Test
    fun `time goes on between packets, for two seconds at most`() {
        play(packet(clock = 100))

        assertThat(tick(900).match?.clock).isEqualTo(100)
        assertThat(tick(100).match).isEqualTo(tracker.state.match?.copy(clock = 101, rune = RuneTimer(RuneTimer.Kind.WATER, 19)))
        assertThat(tick(9000).match?.clock).isEqualTo(102)
    }

    @Test
    fun `a pause stops everything`() {
        play(packet(clock = 100, map = { it.copy(isPaused = true) }))

        val match = tick(1500).match
        assertThat(match?.clock).isEqualTo(100)
        assertThat(match?.isPaused).isTrue()
    }

    // signals

    private val atRune = PLACES.runeTop.copy(x = PLACES.runeTop.x - 1000)

    @Test
    fun `the call to a power rune is on the screen for 5 seconds and its time goes`() {
        play(packet(clock = 340, at = atRune))
        val signal = send(packet(clock = 346, at = atRune)).signal as Signal.Rune

        assertThat(signal.spot).isEqualTo(RuneSpot.TOP)
        assertThat(signal.seconds).isEqualTo(14)
        assertThat(signal.heroX).isWithin(.02f).of(.35f)
        assertThat(signal.heroY).isWithin(.02f).of(.44f)
        assertThat(tick(2000).signal).isEqualTo(signal.copy(seconds = 12))
        send(packet(clock = 349, at = atRune), after = 1)
        assertThat(tick(1999).signal).isNotNull()
        assertThat(tick(1).signal).isNull()
        assertThat(send(packet(clock = 352, at = atRune)).signal).isNull()
    }

    @Test
    fun `nothing is called in a pause, right after joining, in danger, or when it is switched off`() {
        send(packet(clock = 346, at = atRune))
        assertThat(send(packet(clock = 347, at = atRune)).signal).isNull()

        play(packet(clock = 460, at = atRune))
        assertThat(send(packet(clock = 466, at = atRune, map = { it.copy(isPaused = true) })).signal).isNull()

        play(packet(clock = 580, at = atRune))
        assertThat(send(packet(clock = 586, at = atRune, hero = { it.copy(healthPercent = 80) })).signal).isNull()

        tracker.setSignals(isRuneOn = false, isTeleportOn = true)
        play(packet(clock = 700, at = atRune))
        assertThat(send(packet(clock = 706, at = atRune)).signal).isNull()
    }

    @Test
    fun `the silence of a pause is not a gap, three seconds after it are enough`() {
        play(packet(clock = 340, at = atRune))
        send(packet(clock = 340, at = atRune, map = { it.copy(isPaused = true) }))
        send(packet(clock = 340, at = atRune), after = 15)

        assertThat(send(packet(clock = 346, at = atRune), after = 2).signal).isNull()
        assertThat(send(packet(clock = 347, at = atRune), after = 1).signal).isNotNull()
    }

    @Test
    fun `an ally at the spot goes for the rune`() {
        play(packet(clock = 340, at = atRune))

        assertThat(send(packet(clock = 346, at = atRune, minimap = listOf(ally(PLACES.runeTop)))).signal).isNull()
        assertThat(send(packet(clock = 346, at = atRune, minimap = listOf(ally(PLACES.runeTop).copy(image = "minimap_heroinvis")))).signal).isNull()
        val own = GsiMark("minimap_herocircle", 2, LEGION, PLACES.runeTop.x, PLACES.runeTop.y)
        val unplaced = ally(Point(0f, 0f))
        val enemy = ally(PLACES.runeTop).copy(team = 3)
        assertThat(send(packet(clock = 347, at = atRune, minimap = listOf(own, unplaced, enemy))).signal).isNotNull()
    }

    private val base = Point(-7000f, -6500f)
    private val outside = Point(-6000f, -5800f)
    private val noScroll = mapOf("teleport0" to GsiItem("empty"))

    @Test
    fun `leaving the base without a teleport`() {
        play(packet(clock = 200, gold = 100, at = base, items = noScroll))

        assertThat(send(packet(clock = 201, gold = 100, at = outside, items = noScroll)).signal).isInstanceOf(Signal.NoTeleport::class.java)
        assertThat(tick(5000).signal).isNull()
    }

    @Test
    fun `nothing about the teleport early, without gold, with a scroll or the boots, when it is switched off`() {
        fun leave(clock: Int = 200, gold: Int = 100, items: Map<String, GsiItem> = noScroll): Signal? {
            play(packet(clock = clock, gold = gold, at = base, items = items))
            return send(packet(clock = clock, gold = gold, at = outside, items = items)).signal
        }

        assertThat(leave(clock = 180)).isNull()
        assertThat(leave(gold = 99)).isNull()
        assertThat(leave(items = SCROLL)).isNull()
        assertThat(leave(items = noScroll + slots("travel_boots"))).isNull()
        tracker.setSignals(isRuneOn = true, isTeleportOn = false)
        assertThat(leave()).isNull()
        tracker.setSignals(isRuneOn = true, isTeleportOn = true)
        assertThat(leave()).isNotNull()
    }

    @Test
    fun `a switched off signal leaves the minute to the other, and ids grow`() {
        play(packet(clock = 300, gold = 100, at = base, items = noScroll))
        val first = send(packet(clock = 301, gold = 100, at = outside, items = noScroll)).signal!!
        repeat(44) { send(packet(clock = 302 + it, gold = 100, at = atRune, items = noScroll)) }
        assertThat(tracker.state.signal).isNull()
        repeat(16) { send(packet(clock = 454 + it, gold = 100, at = atRune, items = noScroll)) }

        assertThat(tracker.state.signal?.id).isEqualTo(first.id + 1)
    }

    @Test
    fun `death takes the signal off`() {
        play(packet(clock = 340, at = atRune))
        send(packet(clock = 346, at = atRune))

        assertThat(send(packet(clock = 347, at = atRune, hero = { it.dead(20) })).signal).isNull()
    }

    // plate

    @Test
    fun `the next part and how much is missing`() {
        play(packet(clock = 10, gold = 100, items = SCROLL + slots("phase_boots", "blink", "broadsword")))

        assertThat(goal.item.valve).isEqualTo("blade_mail")
        assertThat(goal.buy).isNull()
        assertThat(goal.missingGold).isEqualTo(300)
    }

    @Test
    fun `the secret shop by the place of the hero, and never in Turbo`() {
        val things = SCROLL + slots("buckler")
        val near = secretShop(Point(-5080f, 1947f))
        play(packet(clock = 10, gold = 1500, items = things, minimap = listOf(near)))
        assertThat((tracker.pickGoal("assault", now).match?.plate as Plate.Goal).isSecretShop).isTrue()

        send(packet(clock = 11, gold = 1500, items = things, minimap = listOf(near), at = Point(-5080f, 0f)))
        assertThat(goal.isReady).isTrue()

        send(packet(clock = 12, gold = 1500, items = things, towerHealth = 1300))
        assertThat(goal.isReady).isTrue()
    }

    @Test
    fun `at the fountain the ordinary shop goes first`() {
        play(packet(clock = 10, gold = 1500, items = SCROLL + slots("buckler"), at = base))
        tracker.pickGoal("assault", now)

        assertThat(goal.buy).isNull()
        assertThat(goal.isReady).isTrue()
    }

    private val six = SCROLL + slots("phase_boots", "blade_mail", "black_king_bar", "heavens_halberd", "assault", "desolator")

    @Test
    fun `with six finished items only the buyback is left`() {
        val packet = packet(clock = 10, gold = 700, items = six, hero = { it.copy(buybackCost = 1000) })
        play(packet)
        assertThat(tracker.state.match?.plate).isEqualTo(Plate.SaveForBuyback(300))

        send(packet.copy(player = packet.player!!.copy(gold = 1200)))
        assertThat(tracker.state.match?.plate).isEqualTo(Plate.SaveForBuyback(0))

        send(packet.copy(hero = packet.hero!!.copy(buybackCooldown = 100)))
        assertThat(tracker.state.match?.plate).isNull()

        tracker.pickGoal("swift_blink", now)
        assertThat(goal.item.valve).isEqualTo("swift_blink")
    }

    @Test
    fun `Aegis pushed a finished item into the backpack - there is still no place`() {
        val items = six + mapOf("slot0" to GsiItem("item_aegis"), "slot6" to GsiItem("item_phase_boots", OWN_ID))
        play(packet(clock = 10, gold = 700, items = items, hero = { it.copy(buybackCost = 1000) }))

        assertThat(tracker.state.match?.plate).isEqualTo(Plate.SaveForBuyback(300))
    }

    @Test
    fun `joined in the middle - not golden for three minutes`() {
        send(packet(clock = 600, gold = 9000))
        assertThat(goal.missingGold).isEqualTo(0)
        assertThat(goal.isReady).isFalse()

        repeat(179) { send(packet(clock = 601 + it, gold = 9000)) }
        assertThat(goal.isReady).isFalse()
        send(packet(clock = 780, gold = 9000))
        assertThat(goal.isReady).isTrue()
    }

    // death

    private fun die(gold: Int, seconds: Int, buyback: Int = 800, cooldown: Int = 0): LiveMatch {
        val hero = { hero: GsiHero -> hero.dead(seconds).copy(buybackCost = buyback, buybackCooldown = cooldown) }
        play(packet(clock = 1200, gold = gold))
        repeat(2) { send(packet(clock = 1201 + it, gold = gold, player = { p -> p.copy(deaths = 1) }, hero = hero)) }
        tracker.pickGoal("black_king_bar", now)
        return tracker.state.match!!
    }

    @Test
    fun `a long death - the buyback stays`() {
        val match = die(gold = 1800, seconds = 50)

        assertThat(match.death).isEqualTo(Death(50, isShort = false, buyback = Buyback.STAYS))
        assertThat(goal.buy?.valve).isEqualTo("ogre_axe")
        assertThat(goal.isReady).isTrue()
        assertThat(tick(1000).match?.death?.seconds).isEqualTo(49)
    }

    @Test
    fun `a long death - the part eats the buyback`() {
        assertThat(die(gold = 1700, seconds = 50).death?.buyback).isEqualTo(Buyback.SPENT)
        assertThat(goal.missingGold).isEqualTo(0)
        assertThat(goal.isReady).isFalse()
    }

    @Test
    fun `nothing about the buyback when there is none, no gold for it or the death is short`() {
        assertThat(die(gold = 1700, seconds = 50, cooldown = 10).death).isEqualTo(Death(50, isShort = false))
        assertThat(goal.isReady).isTrue()
        assertThat(die(gold = 700, seconds = 50).death?.buyback).isNull()
        assertThat(die(gold = 900, seconds = 50).death?.buyback).isNull()
        assertThat(die(gold = 1800, seconds = 20).death).isEqualTo(Death(20, isShort = true))
        assertThat(goal.isReady).isTrue()
    }

    // one fight decides the match

    private fun late(clock: Int, gold: Int, reliable: Int = gold, cooldown: Int = 0, items: Map<String, GsiItem> = SCROLL, minimap: List<GsiMark> = barracks(), towerHealth: Int = 1800) =
        packet(clock, gold, items = items, minimap = minimap, towerHealth = towerHealth, player = { it.copy(reliableGold = reliable, unreliableGold = gold - reliable) }, hero = { it.copy(buybackCost = 800, buybackCooldown = cooldown) })

    private fun barracks(radiant: Int = 6, dire: Int = 6) =
        (1..radiant).map { GsiMark("minimap_racks45", 2, "npc_dota_goodguys_melee_rax_$it", 0f, 0f) } +
            (1..dire).map { GsiMark("minimap_racks90", 3, "npc_dota_badguys_range_rax_$it", 0f, 0f) }

    @Test
    fun `from the fortieth minute the plate keeps the buyback`() {
        play(late(2390, gold = 1700))
        tracker.pickGoal("black_king_bar", now)
        assertThat(goal.late).isNull()
        assertThat(goal.isReady).isTrue()

        send(late(2400, gold = 1700))
        assertThat(goal.late).isEqualTo(LateBuyback(LateGame.CLOCK, saving = 0))
        // the same part stays on the plate
        assertThat(goal.buy?.valve).isEqualTo("mithril_hammer")
        assertThat(goal.missingGold).isEqualTo(700)

        // 500 of unreliable gold: a death takes 12 of it
        send(late(2401, gold = 500, reliable = 0))
        assertThat(goal.late).isEqualTo(LateBuyback(LateGame.CLOCK, saving = 312))

        send(late(2402, gold = 2400))
        assertThat(goal.late).isEqualTo(LateBuyback(LateGame.CLOCK, saving = 0))
        assertThat(goal.isReady).isTrue()
    }

    @Test
    fun `gold that a death takes is put aside too, unless it is reliable`() {
        // the worth is 850 of gold and 2250 of Blink: a death takes 77 of the unreliable gold
        play(late(2400, gold = 850, reliable = 100, items = SCROLL + slots("blink")))
        tracker.pickGoal("black_king_bar", now)
        assertThat(goal.late?.saving).isEqualTo(27)

        send(late(2401, gold = 850, reliable = 850, items = SCROLL + slots("blink")))
        assertThat(goal.late?.saving).isEqualTo(0)
    }

    @Test
    fun `two deaths that took no gold - it is not feared any more`() {
        fun die(clock: Int, deaths: Int) = repeat(3) {
            send(late(clock + it, gold = 2100, reliable = 100).let { p -> p.copy(player = p.player!!.copy(deaths = deaths), hero = p.hero!!.dead(60)) })
        }
        play(late(2400, gold = 2100, reliable = 100))
        tracker.pickGoal("black_king_bar", now)
        die(2401, deaths = 1)
        // 810 of gold: a death takes 20 of it
        send(late(2404, gold = 810, reliable = 100))
        assertThat(goal.late?.saving).isEqualTo(10)

        send(late(2405, gold = 2100, reliable = 100).let { it.copy(player = it.player!!.copy(deaths = 1)) })
        die(2406, deaths = 2)
        send(late(2409, gold = 810, reliable = 100).let { it.copy(player = it.player!!.copy(deaths = 2)) })
        assertThat(goal.late?.saving).isEqualTo(0)
    }

    @Test
    fun `Aegis brings the hero back - no gold was lost, the plate does not change`() {
        play(late(2400, gold = 810, reliable = 100))
        tracker.pickGoal("black_king_bar", now)
        send(late(2401, gold = 810, reliable = 100).let { it.copy(hero = it.hero!!.dead(5)) })

        assertThat(goal.late?.saving).isEqualTo(10)
    }

    @Test
    fun `six items late in the match - what a death takes is kept too`() {
        val items = listOf("phase_boots", "blade_mail", "black_king_bar", "heavens_halberd", "assault", "desolator")
        val worth = 700 + items.sumOf { FakeCatalog.get(it).cost }
        play(late(2400, gold = 700, reliable = 100, items = six))

        assertThat(tracker.state.match?.plate).isEqualTo(Plate.SaveForBuyback(800 + worth / 40 - 700))
    }

    @Test
    fun `right after a buyback the gold goes to items`() {
        play(late(2400, gold = 1700, cooldown = 400))
        tracker.pickGoal("black_king_bar", now)
        assertThat(goal.late).isEqualTo(LateBuyback(LateGame.CLOCK, saving = 0, cooldown = 400))
        assertThat(goal.isReady).isTrue()

        send(late(2401, gold = 1700, cooldown = 60))
        assertThat(goal.late).isEqualTo(LateBuyback(LateGame.CLOCK, saving = 0))
        assertThat(goal.isReady).isFalse()
    }

    @Test
    fun `a fallen barracks decides it, in Turbo too, but not a mark missing for a moment`() {
        play(late(1200, gold = 500, towerHealth = 1300))
        tracker.pickGoal("black_king_bar", now)
        send(late(2500, gold = 500, towerHealth = 1300))
        send(late(2501, gold = 500, towerHealth = 1300, minimap = barracks(dire = 5)))
        send(late(2502, gold = 500, towerHealth = 1300))
        assertThat(goal.late).isNull()

        repeat(3) { send(late(2503 + it, gold = 500, towerHealth = 1300, minimap = barracks(dire = 5))) }
        assertThat(goal.late).isEqualTo(LateBuyback(LateGame.ENEMY_BARRACKS, saving = 312))
        send(late(2506, gold = 500, towerHealth = 1300, minimap = emptyList()))
        assertThat(goal.late?.why).isEqualTo(LateGame.ENEMY_BARRACKS)
    }

    @Test
    fun `the own barracks, and never in trying a hero`() {
        play(late(1200, gold = 500))
        tracker.pickGoal("black_king_bar", now)
        repeat(3) { send(late(1201 + it, gold = 500, minimap = barracks(radiant = 4))) }
        assertThat(goal.late?.why).isEqualTo(LateGame.OWN_BARRACKS)

        val demo = MatchTracker(FakeCatalog, PLACES)
        val packet = late(2500, gold = 500).let { it.copy(map = it.map!!.copy(name = "hero_demo_main")) }
        repeat(3) { demo.onPacket(packet, now + it * 1000L) }
        assertThat((demo.pickGoal("black_king_bar", now + 3000).match?.plate as Plate.Goal).late).isNull()
    }

    // the end and the next one

    private fun end(winner: String = "radiant", id: String = "77", player: (GsiPlayer) -> GsiPlayer = { it }) =
        packet(clock = 1500, map = { it.copy(state = "DOTA_GAMERULES_STATE_POST_GAME", winner = winner, matchId = id) }, player = player)

    @Test
    fun `the result for the list`() {
        val score = { p: GsiPlayer -> p.copy(kills = 3, deaths = 2, assists = 1, lastHits = 90, goldPerMinute = 400) }
        play()
        assertThat(tracker.state.summary?.isFinished).isFalse()
        val state = send(end(player = score).copy(items = slots("blink", "recipe_assault", "aegis")))

        val summary = MatchSummary("77", LEGION, true, true, 3, 2, 1, 1500, 400, 90, listOf("blink", "aegis"), true)
        assertThat(state).isEqualTo(LiveState(Link.IDLE, summary = summary))
        assertThat(send(MENU).summary).isEqualTo(summary)
    }

    @Test
    fun `lost, and a winner nobody saw`() {
        play()
        assertThat(send(end(winner = "dire")).summary?.isWin).isFalse()
        assertThat(send(end(winner = "none")).summary?.isWin).isFalse()
        play(packet(map = { it.copy(matchId = "78") }))
        assertThat(send(end(winner = "none", id = "78")).summary?.isWin).isNull()
    }

    @Test
    fun `a match without a number and a match of another player are not for the list`() {
        play(packet(map = { it.copy(matchId = "0") }))
        assertThat(send(end(id = "0")).summary).isNull()
        assertThat(send(end(id = "79", player = { it.copy(accountId = "brother") })).summary).isNull()
        assertThat(send(end(id = "80")).summary).isNotNull()
    }

    @Test
    fun `a hero nobody has advice for still gets the question with other items`() {
        assertThat(play(packet(clock = 100, hero = { it.copy(name = "npc_dota_hero_invoker") })).match?.plate).isEqualTo(Plate.Question(emptyList(), null))
        assertThat(tracker.pickGoal("blink", now).match?.plate).isInstanceOf(Plate.Goal::class.java)
    }

    @Test
    fun `the match knows what else may be built and what is there already`() {
        val match = play(packet(clock = 100, items = slots("phase_boots", "ogre_axe"))).match!!
        assertThat(match.owned).containsExactly("phase_boots", 1, "ogre_axe", 1)
        assertThat(match.options.map(Item::valve)).containsExactly("blink", "blade_mail", "black_king_bar", "heavens_halberd", "assault", "desolator").inOrder()
    }

    @Test
    fun `left the base with a scroll and uses it on the way - no signal`() {
        play(packet(clock = 300, at = base, items = SCROLL))
        send(packet(clock = 301, gold = 500, at = outside, items = SCROLL))
        assertThat(send(packet(clock = 302, gold = 500, at = outside, items = noScroll)).signal).isNull()
    }

    @Test
    fun `the pick goes on in a new tracker, but only in the same match`() {
        play()
        tracker.pickGoal("assault", now)
        val picked = tracker.lastPick
        assertThat(picked).isEqualTo(PickedGoal("77", "assault", had = 0))

        val later = MatchTracker(FakeCatalog, PLACES, picked = picked)
        assertThat(later.lastPick).isEqualTo(picked)
        assertThat((later.onPacket(packet(clock = 20), now).match?.plate as Plate.Goal).item.valve).isEqualTo("assault")

        val other = MatchTracker(FakeCatalog, PLACES, picked = picked)
        other.onPacket(packet(clock = 20, map = { it.copy(matchId = "78") }), now)
        assertThat(other.lastPick).isNull()
    }

    @Test
    fun `the owner of the phone is remembered between launches and can be forgotten`() {
        assertThat(tracker.owner).isNull()
        play()
        assertThat(tracker.owner).isEqualTo("owner")
        val later = MatchTracker(FakeCatalog, PLACES, owner = "brother")
        assertThat(later.onPacket(end(), now).summary).isNull()
        assertThat(later.owner).isEqualTo("brother")
        later.forgetOwner()
        assertThat(later.onPacket(end(), now).summary).isNotNull()
    }

    @Test
    fun `no result while heroes are picked`() {
        assertThat(send(packet(clock = -5)).summary).isNull()
    }

    @Test
    fun `incomplete when opened after the first minute or silent for more than two`() {
        assertThat(send(packet(clock = 61)).summary?.isComplete).isFalse()
        assertThat(send(packet(clock = 60, map = { it.copy(matchId = "78") })).summary?.isComplete).isTrue()
        assertThat(send(packet(clock = 180, map = { it.copy(matchId = "78") }), after = 120).summary?.isComplete).isTrue()
        assertThat(send(packet(clock = 301, map = { it.copy(matchId = "78") }), after = 121).summary?.isComplete).isFalse()
    }

    @Test
    fun `a new match starts from nothing`() {
        play(packet(clock = 100, items = SCROLL + slots("phase_boots")))
        tracker.pickGoal("desolator", now)
        send(end())
        send(packet(clock = -50, map = { it.copy(matchId = "78") }))

        assertThat(tracker.state.match?.plate).isInstanceOf(Plate.Question::class.java)
        assertThat(tracker.state.summary).isNull()
    }

    @Test
    fun `a new match without a number is known by its time`() {
        val bots = { map: GsiMap -> map.copy(matchId = "0") }
        play(packet(clock = 100, map = bots))
        tracker.pickGoal("desolator", now)
        send(packet(clock = -50, map = bots))

        assertThat(tracker.state.match?.plate).isInstanceOf(Plate.Question::class.java)
    }

    @Test
    fun `the same match goes on after the menu`() {
        play(packet(clock = 100))
        tracker.pickGoal("desolator", now)
        send(MENU)
        send(packet(clock = 130))

        assertThat(goal.item.valve).isEqualTo("desolator")
        assertThat(tracker.state.summary?.isComplete).isTrue()
    }

    private fun demo(clock: Int, items: Map<String, GsiItem>, level: Int, hero: String = LEGION) = packet(
        clock = clock, items = items, player = { it.copy(gold = 99_999) }, hero = { it.copy(level = level, name = hero) },
        map = { it.copy(name = "hero_demo_main", matchId = "0", customGame = "hero_demo") },
    )

    @Test
    fun `a hero that was reset in Demo Hero starts from nothing`() {
        send(demo(600, slots("phase_boots", "blink"), level = 6))
        assertThat(goal.item.valve).isEqualTo("blade_mail")
        send(demo(610, emptyMap(), level = 1))
        assertThat(goal.item.valve).isEqualTo("phase_boots")
        send(demo(620, emptyMap(), level = 1, hero = SNIPER))
        assertThat(goal.item.valve).isEqualTo("ultimate_scepter")
    }

    @Test
    fun `Demo Hero has one shop and is not a match somebody joined late`() {
        val plate = send(demo(600, slots("phase_boots", "blink", "blade_mail", "black_king_bar", "heavens_halberd"), level = 6)).match?.plate as Plate.Goal
        assertThat(plate.item.valve).isEqualTo("assault")
        assertThat(plate.isReady).isTrue()
        assertThat(plate.isSecretShop).isFalse()
    }
}
