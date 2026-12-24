package n7.ad2.companion.engine

/**
 * Turns packets of Dota into what the phone shows. It has no clock and no threads of its own:
 * `now` is wall time in milliseconds, all the calls come from one thread.
 *
 * @param picked the pick of the last time, it goes on when the same match comes
 * @param lastSignalId numbers of signals go on from here: the screen remembers the last one even when the app was killed
 */
class MatchTracker(
    private val catalog: Catalog,
    private val places: MapPlaces,
    owner: String? = null,
    private val picked: PickedGoal? = null,
    private var lastSignalId: Int = 0,
) {

    var state: LiveState = LiveState()
        private set

    private var match: TrackedMatch? = null

    /** The first account that played with this phone, matches of others are not kept. */
    var owner: String? = owner
        private set

    private var isRuneOn = true
    private var isTeleportOn = true

    fun onPacket(packet: GsiPacket, now: Long): LiveState {
        val map = packet.map
        if (map == null || !packet.isOwnGame()) {
            state = LiveState(Link.IDLE, summary = match?.summary.takeIf { map == null })
            return state
        }
        owner = owner ?: packet.player?.accountId
        val current = match?.takeIf { it.isSame(map) } ?: TrackedMatch(map.matchId ?: NO_ID, catalog, places) { ++lastSignalId }.also { new ->
            picked?.let(new::restore)
        }
        match = current
        current.onPacket(packet, isListed = packet.player?.accountId == owner, isRuneOn = isRuneOn, isTeleportOn = isTeleportOn, now = now)
        return if (map.isOver) LiveState(Link.IDLE, summary = current.summary).also { state = it } else show(current, now)
    }

    /** Moves the time between packets, about four times a second. */
    fun onTick(now: Long): LiveState = live?.let { show(it, now) } ?: state

    /** The player said what to build. */
    fun pickGoal(valve: String, now: Long): LiveState {
        val current = live ?: return state
        current.pick(catalog.item(valve) ?: return state, now)
        return show(current, now)
    }

    /** The player saw the ultimate of this enemy, or takes it back. */
    fun markUltimate(valve: String, now: Long): LiveState {
        val current = live ?: return state
        current.markUltimate(valve, now)
        return show(current, now)
    }

    /** A signal that is off does not use up the minute between signals. */
    fun setSignals(isRuneOn: Boolean, isTeleportOn: Boolean) {
        this.isRuneOn = isRuneOn
        this.isTeleportOn = isTeleportOn
    }

    /** What the player picked by hand in this match and has not bought yet. */
    val lastPick: PickedGoal? get() = match.let { if (it == null) picked else it.picked }

    /** The next account that plays is the owner: the phone is being connected again. */
    fun forgetOwner() {
        owner = null
    }

    private val live get() = match?.takeIf { state.match != null }

    private fun show(match: TrackedMatch, now: Long): LiveState {
        state = LiveState(match.link(now), match.show(now), match.signal(now), match.summary)
        return state
    }

    private fun GsiPacket.isOwnGame() = !isWatching && player?.activity == "playing" && map != null &&
        (map.isHeroDemo || map.name == "start" && map.customGame.isNullOrEmpty()) && map.state != "DOTA_GAMERULES_STATE_DISCONNECT"
}

internal const val NO_ID = "0"

private val GsiMap.hasWinner get() = !winner.isNullOrEmpty() && winner != "none"
internal val GsiMap.isOver get() = hasWinner || state == "DOTA_GAMERULES_STATE_POST_GAME"

/** One match from the first packet to the last. */
internal class TrackedMatch(private val id: String, private val catalog: Catalog, private val places: MapPlaces, private val nextSignalId: () -> Int) {

    var summary: MatchSummary? = null
        private set

    private var purchases = Purchases(catalog)
    private var candidates = Candidates(catalog)
    private var goals = GoalChooser(catalog)
    private val plates = PlateBuilder(catalog)
    private val deaths = DeathWatch()
    private val gate = SignalGate()
    private val runeCaller = RuneCaller(places)
    private val baseExit = BaseExit()
    private val enemies = EnemyWatch(catalog)
    private val leftovers = Leftovers(catalog)
    private val late = LateWatch()

    /** Deaths of this match that took no unreliable gold, as in New Player Mode: after two of them it is not put aside for. */
    private var freeDeaths = 0
    private var unreliableAlive = 0

    /** The least unreliable gold of the death that is going on. */
    private var unreliableDead: Int? = null

    private var packet = GsiPacket()
    private var packetAt: Long? = null
    private var gameTime = 0
    private var isOver = false

    private var isTurbo = false
    private var owned = emptyMap<String, Int>()
    private var options = emptyList<Item>()
    private var against = emptyMap<String, Hero>()
    private var forgotten: Forgotten? = null
    private var question: Plate.Question? = null
    private var plate: Plate? = null
    private var death: Death? = null
    private var called: Signal? = null
    private var calledAt = 0L

    private var isComplete = true
    private var isWin: Boolean? = null

    /** The phone came in the middle and does not know everything that was bought. */
    private var unsureUntil = 0L

    private val map get() = packet.map ?: GsiMap()
    private val player get() = packet.player ?: GsiPlayer()
    private val hero get() = packet.hero ?: GsiHero()
    private val knownHero get() = hero.name?.let(catalog::hero)
    private val phase
        get() = when (map.state) {
            "DOTA_GAMERULES_STATE_PRE_GAME" -> Phase.START
            "DOTA_GAMERULES_STATE_GAME_IN_PROGRESS" -> Phase.PLAY
            else -> Phase.PICK
        }

    /** Matches with bots have no id, a new one is known by the time that went back. */
    fun isSame(map: GsiMap): Boolean = when (map.matchId) {
        null -> true
        NO_ID -> id == NO_ID && (!isOver || map.isOver) && (map.gameTime ?: gameTime) >= gameTime
        else -> id == map.matchId
    }

    /** @param isListed the match belongs to the owner of the phone */
    fun onPacket(packet: GsiPacket, isListed: Boolean, isRuneOn: Boolean, isTeleportOn: Boolean, now: Long) {
        val silence = packetAt?.let { now - it }
        // here it is still the packet before: in a pause Dota is silent, it is not a gap
        val isGap = silence == null || silence > FADES && !map.isPaused
        val hero = packet.hero
        if (packet.map?.isHeroDemo == true && hero != null && this.packet.hero?.let { it.isReset(hero) } == true) startOver()
        this.packet = packet
        packetAt = now
        gameTime = map.gameTime ?: gameTime
        isOver = map.isOver
        val clock = map.clock ?: 0
        if (!map.isHeroDemo && (silence == null && clock > FIRST_MINUTE || silence != null && silence > LONG_SILENCE)) {
            isComplete = false
            unsureUntil = now + UNSURE
        }
        gate.update(this.hero, isGap, map.isPaused, now)
        val isStrategy = map.state == "DOTA_GAMERULES_STATE_STRATEGY_TIME"
        if (isStrategy || phase != Phase.PICK) enemies.update(packet, isStrategy, gameTime)
        if (phase != Phase.PICK) play(now)
        if (phase == Phase.PLAY) call(clock, isRuneOn, isTeleportOn, now)
        if (phase == Phase.PLAY || isOver) sum(isListed, clock)
    }

    /** "Demo Hero" goes on with another hero, or with the same one from the first level. */
    private fun GsiHero.isReset(next: GsiHero) = name != null && next.name != null && name != next.name || next.level in 1..<level

    private fun startOver() {
        purchases = Purchases(catalog)
        candidates = Candidates(catalog)
        goals = GoalChooser(catalog)
        plate = null
    }

    val picked: PickedGoal? get() = goals.byHand?.takeIf { id != NO_ID }?.let { PickedGoal(id, it.item.valve, it.had) }

    fun restore(picked: PickedGoal) {
        if (picked.matchId == id) catalog.item(picked.valve)?.let { goals.restore(it, picked.had) }
    }

    fun pick(item: Item, now: Long) {
        goals.pick(item)
        question = null
        if (phase != Phase.PICK) plan(now)
    }

    fun markUltimate(valve: String, now: Long) = enemies.markUltimate(valve, gameTime + if (map.isPaused) 0 else ((now - (packetAt ?: now)) / SECOND).toInt())

    fun link(now: Long): Link {
        val silence = now - (packetAt ?: now)
        return when {
            silence > if (map.isPaused) LOST_PAUSED else LOST -> Link.LOST
            silence > FADES && !map.isPaused -> Link.FADING
            else -> Link.LIVE
        }
    }

    fun show(now: Long): LiveMatch {
        val passed = passed(now)
        val clock = map.clock?.plus(passed)
        val phase = phase
        return LiveMatch(
            phase = phase,
            hero = knownHero,
            clock = clock.takeIf { phase != Phase.PICK },
            isPaused = map.isPaused,
            rune = if (phase == Phase.PLAY && clock != null) runeTimer(clock, hero.place, places) else null,
            death = death?.let { it.copy(seconds = maxOf(0, it.seconds - passed)) },
            plate = firstShopping() ?: question ?: plate,
            options = options,
            owned = owned,
            skill = if (phase == Phase.PICK) null else knownHero?.skills?.let { nextSkill(it, hero, packet.abilities, packet.talents) },
            enemies = enemies.show(gameTime + passed),
            against = against,
            forgotten = forgotten.takeIf { death == null && hero.isAlive },
            craft = if (phase == Phase.PLAY && clock != null) craft(clock) else null,
        )
    }

    /** Before the horn, until the gold is spent on these things or on others. While heroes are picked Dota does not say what is bought. */
    private fun firstShopping(): Plate.Start? {
        val start = knownHero?.start.orEmpty().mapNotNull(catalog::item)
        if (phase == Phase.PLAY || player.gold < SHOPPING_OVER || goals.byHand != null) return null
        val isOwnWay = owned.keys.any { valve -> start.none { it.valve == valve } && (catalog.item(valve)?.cost ?: 0) >= OWN_WAY }
        if (isOwnWay) return null
        val items = start.groupingBy { it }.eachCount().map { (item, count) -> StartItem(item, count, isOwned = (owned[item.valve] ?: 0) >= count) }
        return if (items.all(StartItem::isOwned)) null else Plate.Start(items, start.sumOf(Item::cost))
    }

    /**
     * Dota does not send how many stones there are, so it waits until they could have been gathered, and talks at rest
     * or for half a minute from time to time.
     */
    private fun craft(clock: Int): Craft? {
        val place = packet.items?.get("neutral0")?.name ?: return null
        if (map.isHeroDemo || death == null && !isAtFountain() && clock % CRAFT_EVERY >= CRAFT_STAYS) return null
        val open = catalog.neutrals.indexOfLast { clock >= it.start + CRAFT_AFTER }
        val own = catalog.neutrals.indexOfFirst { place.removePrefix(ITEM) in it.items }
        return when {
            open < 0 -> null
            place == EMPTY -> Craft.FIRST
            own in 0..<open -> Craft.BETTER
            else -> null
        }
    }

    fun signal(now: Long): Signal? {
        if (now - calledAt >= SIGNAL_STAYS) called = null
        val signal = called
        return if (signal is Signal.Rune) signal.copy(seconds = maxOf(0, signal.seconds - ((now - calledAt) / SECOND).toInt())) else signal
    }

    /** Whole seconds since the packet; after two of them nobody knows what is going on. */
    private fun passed(now: Long): Int = if (map.isPaused) 0 else ((now - (packetAt ?: now)).coerceIn(0, GUESSED) / SECOND).toInt()

    private fun play(now: Long) {
        packet.buildings[player.team]?.filterKeys { "tower1" in it }?.values?.firstOrNull()?.let { isTurbo = it != TOWER_HEALTH }
        packet.items?.let { owned = purchases.update(it, player.gold, isKept = hero.name == "npc_dota_hero_lone_druid", now = now, hasScepter = hero.hasScepter) }
        forgotten = if (map.isHeroDemo) null else packet.items?.let { leftovers.update(it, purchases::isOwn, knownHero, gameTime) }
        candidates.forget(purchases.undone)
        death = deaths.update(hero, player.deaths)
        watchDeathLoss()
        if (phase == Phase.PLAY) late.update(packet, isTurbo)
        val rivals = enemies.show(gameTime).map(Enemy::hero)
        against = rivals.flatMap { rival -> catalog.against.mapNotNull { (item, heroes) -> heroes[rival.valve]?.let { Triple(item, rival, it) } } }
            .sortedBy { (_, _, times) -> times }.associate { (item, rival) -> item to rival }
        val wanted = knownHero?.let { candidates.of(it, owned, hero, map.clock ?: 0, isTurbo, rivals.map(Hero::valve).toSet()) }.orEmpty()
        val fitting = if (isFull()) wanted.filter { it.valve == "aghanims_shard" || isGrownFromOwned(it) } else wanted
        options = fitting.take(USUAL)
        val facts = GoalChooser.Facts(
            hero = knownHero,
            candidates = fitting,
            owned = owned,
            isStarted = phase == Phase.PLAY,
            isAtRest = death != null || isAtFountain(),
            hasScepter = hero.hasScepter,
            hasShard = hero.hasShard,
            undone = purchases.undone,
        )
        question = goals.update(facts, now)
        plan(now)
    }

    private fun plan(now: Long) {
        val goal = goals.goal
        if (goal != null) {
            val shown = plate as? Plate.Goal
            val canBuyBack = hero.buybackCooldown == 0 && hero.buybackCost in 1..player.gold
            val reserve = late.why?.let(::reserve)
            val next = when {
                canBuyBack && death?.isShort == false -> planWithBuyback(goal, shown)
                reserve != null -> build(goal, player.gold - reserve.second, shown).copy(late = reserve.first)
                else -> build(goal, player.gold, shown)
            }
            plate = if (now < unsureUntil) next.copy(isReady = false) else next
        } else if (isFull()) {
            val kept = late.why?.let(::reserve)?.second ?: hero.buybackCost
            plate = Plate.SaveForBuyback(maxOf(0, kept - player.gold)).takeIf { hero.buybackCooldown == 0 }
        } else {
            // nothing to advise, but the player may have a plan
            plate = Plate.Question(emptyList(), null).takeIf { hero.name != null }
        }
    }

    /** One fight decides the match: what the plate says about the buyback, and how much of the gold is not for items. */
    private fun reserve(why: LateGame): Pair<LateBuyback, Int>? {
        if (hero.buybackCooldown > SOON) return LateBuyback(why, saving = 0, cooldown = hero.buybackCooldown) to 0
        val cost = hero.buybackCost.takeIf { it > 0 } ?: return null
        // dead, it has been taken already; Aegis and Wraith King take nothing, but they are not counted deaths
        val loss = if (death != null || freeDeaths >= FREE_DEATHS) 0 else deathLoss(cost, player.reliableGold, netWorth())
        val kept = cost + loss
        return LateBuyback(why, saving = maxOf(0, kept - player.gold)) to kept
    }

    private fun netWorth() = player.gold + owned.entries.sumOf { (name, count) -> catalog.price(name) * count }

    /** Aegis and Wraith King are not deaths, so only the counted ones are looked at. */
    private fun watchDeathLoss() {
        if (hero.isAlive) {
            unreliableDead?.let { least -> if (unreliableAlive >= NOTICED && least >= unreliableAlive - KEPT) freeDeaths++ }
            unreliableDead = null
            unreliableAlive = player.unreliableGold
        } else if (death != null) {
            unreliableDead = minOf(unreliableDead ?: player.unreliableGold, player.unreliableGold)
        }
    }

    private fun planWithBuyback(goal: Item, shown: Plate.Goal?): Plate.Goal {
        val keeping = build(goal, player.gold - hero.buybackCost, shown = null)
        val spending = build(goal, player.gold, shown)
        val buyback = when {
            keeping.parts.all(Part::isOwned) -> null
            keeping.missingGold == 0 -> Buyback.STAYS
            spending.missingGold == 0 -> Buyback.SPENT
            else -> null
        }
        death = death?.copy(buyback = buyback)
        return if (buyback == Buyback.STAYS) keeping else spending.copy(isReady = false)
    }

    private fun build(goal: Item, gold: Int, shown: Plate.Goal?): Plate.Goal {
        val shop = when {
            isTurbo || map.isHeroDemo -> PlateBuilder.SecretShop.HERE
            death != null || isAtFountain() -> PlateBuilder.SecretShop.LAST
            packet.minimap.any { it.image == "minimap_secretshop" && hero.isCloserThan(AT_SHOP, it.place) } -> PlateBuilder.SecretShop.HERE
            else -> PlateBuilder.SecretShop.FAR
        }
        return plates.build(goal, owned, gold, shop, shown)
    }

    private fun call(clock: Int, isRuneOn: Boolean, isTeleportOn: Boolean, now: Long) {
        if (!hero.isAlive) called = null
        val place = hero.place
        runeCaller.look(clock, place.takeIf { hero.isAlive })
        val isLeaving = place != null && fountain?.let { baseExit.isLeaving(place.distanceTo(it)) } == true
        // the base is left with a scroll: it may be spent on the next step
        if (isLeaving && hasTeleport()) baseExit.onCalled()
        if (place == null || !gate.isOpen(now)) return

        val spot = if (isRuneOn) runeCaller.spotFor(clock, place, hero.healthPercent, allies()) else null
        called = when {
            spot != null -> {
                runeCaller.onCalled(clock)
                Signal.Rune(nextSignalId(), spot, runeTime(clock) - clock, place.shareX, place.shareY)
            }

            isTeleportOn && isLeaving && clock > TELEPORT_FROM && player.gold >= TELEPORT_PRICE && !hasTeleport() -> {
                baseExit.onCalled()
                Signal.NoTeleport(nextSignalId())
            }

            else -> return
        }
        calledAt = now
        gate.use(now)
    }

    private fun hasTeleport(): Boolean {
        val items = packet.items ?: return true
        return items["teleport0"]?.name.let { it != null && it != EMPTY } || items(HERO_SLOTS).any { it.startsWith("travel_boots") }
    }

    /** Heroes of the team with a known place; the ones without it stand in the very middle. */
    private fun allies(): List<Point> = packet.minimap
        .filter { it.isHero && it.team == TEAMS[player.team] && it.unit != hero.name }
        .map(GsiMark::place)
        .filter { it != Point(0f, 0f) }

    private val fountain
        get() = when (player.team) {
            "radiant" -> places.fountainRadiant
            "dire" -> places.fountainDire
            else -> null
        }

    private fun isAtFountain() = fountain?.let { hero.isCloserThan(BaseExit.BASE, it) } == true

    private fun GsiHero.isCloserThan(distance: Float, to: Point) = place?.let { it.distanceTo(to) <= distance } == true

    private fun items(slots: IntRange) = slots.mapNotNull { packet.items?.get("slot$it")?.name?.removePrefix(ITEM) }.filter { it != EMPTY && !it.startsWith(RECIPE) }

    /** There are six finished items, a new one has nowhere to go. One of them may be in the backpack while Aegis has its place. */
    private fun isFull(): Boolean = items(ALL_SLOTS).count { catalog.isFinished(it, knownHero) } >= HERO_SLOTS.count()

    private fun isGrownFromOwned(item: Item) = catalog.pieces(item).any { it in owned && (catalog.item(it)?.cost ?: 0) >= BIG_PRICE }

    private fun sum(isListed: Boolean, clock: Int) {
        if (map.hasWinner) isWin = map.winner == player.team
        val heroValve = hero.name ?: summary?.heroValve
        summary = if (!isListed || id == NO_ID || heroValve == null) {
            null
        } else {
            MatchSummary(
                matchId = id,
                heroValve = heroValve,
                isFinished = isOver,
                isWin = isWin,
                kills = player.kills,
                deaths = player.deaths,
                assists = player.assists,
                durationSeconds = clock,
                goldPerMinute = player.goldPerMinute,
                lastHits = player.lastHits,
                items = items(HERO_SLOTS),
                isComplete = isComplete,
            )
        }
    }

    private companion object {
        const val SECOND = 1_000L
        const val GUESSED = 2_000L
        const val FADES = 5_000L
        const val LOST = 20_000L

        /** In a pause nothing changes and Dota only says from time to time that it is here. */
        const val LOST_PAUSED = 40_000L
        const val LONG_SILENCE = 120_000L
        const val FIRST_MINUTE = 60
        const val UNSURE = 180_000L
        const val SHOPPING_OVER = 150
        const val CRAFT_AFTER = 300
        const val CRAFT_EVERY = 180
        const val CRAFT_STAYS = 30

        /** Something else of this price is bought instead of the advice, a ward is bought beside it. */
        const val OWN_WAY = 100
        const val SIGNAL_STAYS = 5_000L

        /** The first tower of an ordinary game, in Turbo it has less. */
        const val TOWER_HEALTH = 1800
        const val AT_SHOP = 2000f
        /** Seconds of the cooldown of the buyback: it will be there before the next fight. */
        const val SOON = 60

        /** A gold of the last moment may hide one loss. */
        const val FREE_DEATHS = 2

        /** Unreliable gold whose loss would be seen, and what may be gained in the same moment. */
        const val NOTICED = 50
        const val KEPT = 10
        const val TELEPORT_FROM = 180
        const val TELEPORT_PRICE = 100
        val HERO_SLOTS = 0..5
        val ALL_SLOTS = 0..8
        val TEAMS = mapOf("radiant" to 2, "dire" to 3)
    }
}
