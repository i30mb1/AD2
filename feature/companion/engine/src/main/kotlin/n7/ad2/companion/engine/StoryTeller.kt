package n7.ad2.companion.engine

import kotlin.math.abs

/** Goes through the packets of one match again, after it, and finds what is worth telling about. */
class StoryTeller(private val catalog: Catalog) {

    private val purchases = Purchases(catalog)
    private val deathWatch = DeathWatch()
    private val enemies = EnemyWatch(catalog)
    private val late = LateWatch()

    private val bought = LinkedHashMap<String, StoryPurchase>()
    private val deaths = mutableListOf<StoryDeath>()

    /** The last seconds of the life, the newest is the last. */
    private val moments = ArrayDeque<Moment>()

    /** The hero is dead; it is on the list when the score says so. */
    private var fallen: StoryDeath? = null
    private var isFallenListed = false

    private var seenAt: Long? = null
    private var isPaused = false
    private var clock = 0
    private var isRadiant = true
    private var isTurbo = false
    private var isWhole = true

    /** The last packet of the life: the gold, what the buyback costs and when it is there again. */
    private var aliveGold: Int? = null
    private var buybackCost = 0
    private var buybackCooldown = 0

    /** Seconds on the clock when a purchase took the gold of the buyback. */
    private var spentBuybackAt: Int? = null

    /** The gold and the prices of everything the player has. */
    private var worth = 0

    /** @param now wall time of the packet in milliseconds */
    fun add(packet: GsiPacket, now: Long) {
        val map = packet.map ?: return
        val time = map.gameTime ?: 0
        val isStrategy = map.state == "DOTA_GAMERULES_STATE_STRATEGY_TIME"
        val isOn = map.state == "DOTA_GAMERULES_STATE_PRE_GAME" || map.state == "DOTA_GAMERULES_STATE_GAME_IN_PROGRESS"
        if (isStrategy || isOn) enemies.update(packet, isStrategy, time)
        if (!isOn) return
        val silence = seenAt?.let { now - it }
        val isAway = if (silence == null) (map.clock ?: 0) > FIRST_MINUTE else silence > LONG_SILENCE && !isPaused
        if (isAway) isWhole = false
        seenAt = now
        isPaused = map.isPaused
        clock = map.clock ?: clock
        isRadiant = packet.player?.team != "dire"
        packet.buildings[packet.player?.team]?.firstTower()?.let { isTurbo = it != TOWER_HEALTH }
        if (map.state == "DOTA_GAMERULES_STATE_GAME_IN_PROGRESS") late.update(packet, isTurbo)
        val hero = packet.hero ?: return
        look(packet, hero, isAway, now)
        live(packet, hero, time)
    }

    /** null when there was nothing to see. */
    fun tell(): MatchStory? {
        if (seenAt == null) return null
        val last = fallen?.takeIf { isFallenListed }?.let { it.copy(seconds = clock - it.at) }
        return MatchStory(bought.values.toList(), deaths + listOfNotNull(last), isRadiant, isTurbo, isWhole, clock)
    }

    // ---- purchases

    private fun look(packet: GsiPacket, hero: GsiHero, isAway: Boolean, now: Long) {
        val items = packet.items ?: return
        val owned = purchases.update(items, packet.player?.gold ?: 0, isKept = hero.name == "npc_dota_hero_lone_druid", now = now, hasScepter = hero.hasScepter)
        worth = (packet.player?.gold ?: 0) + owned.entries.sumOf { (name, count) -> catalog.price(name) * count }
        val known = hero.name?.let(catalog::hero)
        val isEaten = hero.hasScepter && SCEPTER in bought && SCEPTER !in owned
        val inside = listOfNotNull("aghanims_shard".takeIf { hero.hasShard }, "ultimate_scepter_2".takeIf { isEaten })
        purchases.undone.forEach { undone -> if (undone !in owned) bought.remove(undone) }
        (owned.keys.filter { catalog.isFinished(it, known) } + inside).forEach { valve ->
            // the next levels of Dagon are the same thing
            val isKnown = bought.keys.any { it == valve || it.startsWith(DAGON) && valve.startsWith(DAGON) }
            if (!isKnown) bought[valve] = StoryPurchase(valve, clock.takeIf { !isAway })
        }
    }

    private fun Map<String, Int>.firstTower() = filterKeys { "tower1" in it }.values.firstOrNull()

    // ---- deaths

    /**
     * @property gold without what the buyback costs
     * @property near Valve names of the enemies beside the hero
     * @property missing ... and of those who are out of sight, empty when it is nothing to be afraid of
     */
    private class Moment(
        val time: Int,
        val health: Int,
        val gold: Int,
        val freeGold: Int,
        val near: Set<String>,
        val missing: Set<String>,
        val isAlone: Boolean,
        val isBarReady: Boolean,
    )

    private fun live(packet: GsiPacket, hero: GsiHero, time: Int) {
        val isCounted = deathWatch.update(hero, packet.player?.deaths ?: 0) != null
        if (hero.isAlive) {
            val gold = packet.player?.gold ?: 0
            val before = aliveGold
            val isSpent = before != null && hero.buybackCost > 0 && hero.buybackCooldown == 0 && before >= hero.buybackCost && gold < hero.buybackCost
            if (isSpent && before - gold >= SPENT) spentBuybackAt = clock
            // given back to the shop, or earned again
            if (gold >= hero.buybackCost) spentBuybackAt = null
            aliveGold = gold
            buybackCost = hero.buybackCost
            buybackCooldown = hero.buybackCooldown
            fallen?.let { if (isFallenListed) deaths += it.copy(seconds = clock - it.at) }
            fallen = null
            isFallenListed = false
            moments += moment(packet, hero, time)
            while (time - moments.first().time > WATCHED || moments.first().time > time) moments.removeFirst()
            return
        }
        if (fallen == null && moments.isNotEmpty()) {
            fallen = fall(hero, time, moment(packet, hero, time).near)
            moments.clear()
        }
        // the gold of the next life is counted from its first packet
        aliveGold = null
        if (isCounted && fallen != null) isFallenListed = true
    }

    private fun moment(packet: GsiPacket, hero: GsiHero, time: Int): Moment {
        val place = hero.place
        fun far(mark: GsiMark) = if (place == null) Float.MAX_VALUE else mark.place.distanceTo(place)
        val friends = packet.minimap.filter { it.isHero && it.team == (if (isRadiant) RADIANT else DIRE) && it.unit != hero.name && it.place != Point(0f, 0f) }.map(::far)
        val near = packet.minimap.filter { it.image == "minimap_enemyicon" && far(it) < NEAR }.mapNotNull(GsiMark::unit).toSet()
        val missing = enemies.show(time).filter { !it.isDead && (it.unseen ?: 0) in MISSING_FROM..MISSING_TO }.map { it.hero.valve }.toSet()
        val isOver = place != null && !hero.isSmoked && isOverRiver(place)
        val canAct = !hero.isStunned && !hero.isHexed && !hero.isMuted && !hero.isMagicImmune
        val gold = packet.player?.gold ?: 0
        return Moment(
            time = time,
            health = hero.healthPercent,
            gold = gold,
            freeGold = gold - if (hero.buybackCooldown == 0) hero.buybackCost + lateLoss(packet, hero) else 0,
            near = near,
            missing = if (isOver && missing.size >= MANY && friends.count { it < NEAR } < 2) missing else emptySet(),
            isAlone = isOver && friends.isNotEmpty() && friends.none { it < HELP },
            isBarReady = canAct && near.isNotEmpty() && HERO_SLOTS.any { packet.items?.get(it)?.run { isReady && name == BAR } == true },
        )
    }

    /** Late in the match the plate keeps what a death takes too: keeping it is no mistake. */
    private fun lateLoss(packet: GsiPacket, hero: GsiHero) = if (late.why == null) 0 else deathLoss(hero.buybackCost, packet.player?.reliableGold ?: 0, worth)

    /** The river is not straight: in the side lanes it is closer to the enemies. */
    private fun isOverRiver(place: Point) = (if (isRadiant) 1 else -1) * (place.x + place.y) > OVER_RIVER + BEND * abs(place.x - place.y)

    /** @param killers the enemies beside the hero in the moment of the death */
    private fun fall(hero: GsiHero, time: Int, killers: Set<String>): StoryDeath {
        val fight = moments.filter { time - it.time <= FIGHT }
        val best = fight.maxOfOrNull(Moment::health) ?: 0
        val start = fight.indexOfLast { it.health >= best - SCRATCH }
        // null: the packets were late and nobody saw how it began
        val before = fight.getOrNull(start)
        val isBuybackSpent = isBuybackSpent(hero.respawnSeconds)
        val causes = listOfNotNull(DeathCause.NO_BUYBACK.takeIf { isBuybackSpent }) + if (before == null) {
            emptyList()
        } else {
            val after = fight.drop(start + 1)
            val came = after.flatMapTo(killers.toMutableSet(), Moment::near)
            val weak = moments.takeLastWhile { it.health <= WEAK }
            listOfNotNull(
                DeathCause.BAR_UNUSED.takeIf { after.longest(Moment::isBarReady) >= BAR_LONG },
                DeathCause.ENEMIES_MISSING.takeIf { before.missing.any(came::contains) },
                DeathCause.ALONE.takeIf { before.isAlone },
                DeathCause.LOW_HEALTH.takeIf { hero.name != ALWAYS_WEAK && weak.longest { true } >= WEAK_LONG },
                // the gold was spent in the fight, on the wrong thing
                DeathCause.GOLD_UNSPENT.takeIf { before.freeGold >= MUCH_GOLD && !isBuybackSpent },
            )
        }
        return StoryDeath(clock, hero.place?.let { MapShare(it.shareX, it.shareY) }, 0, (before ?: moments.last()).gold, causes)
    }

    /** One fight decided the match, the death was long and a purchase shortly before it took the buyback. */
    private fun isBuybackSpent(respawn: Int): Boolean {
        val gold = aliveGold ?: return false
        val spentAt = spentBuybackAt ?: return false
        return late.why != null && respawn >= LONG_DEATH && buybackCooldown == 0 && gold < buybackCost && clock - spentAt <= SPENT_BEFORE
    }

    /** Seconds of the longest piece where it was so all the time. */
    private fun List<Moment>.longest(isSo: (Moment) -> Boolean): Int {
        var longest = 0
        var since: Int? = null
        forEach { moment ->
            since = if (isSo(moment)) since ?: moment.time else null
            longest = maxOf(longest, moment.time - (since ?: moment.time))
        }
        return longest
    }

    private companion object {
        const val FIRST_MINUTE = 60
        const val LONG_SILENCE = 120_000L

        /** The first tower of an ordinary game, in Turbo it has less. */
        const val TOWER_HEALTH = 1800
        const val SCEPTER = "ultimate_scepter"
        const val DAGON = "dagon"
        const val BAR = "item_black_king_bar"
        val HERO_SLOTS = (0..5).map { "slot$it" }

        /** Seconds kept before a death, and how many of them may be the fight. */
        const val WATCHED = 40
        const val FIGHT = 20

        /** Percents of health that are not a fight yet. */
        const val SCRATCH = 5
        const val WEAK = 25
        const val WEAK_LONG = 12

        /** Huskar is strong when his health is low. */
        const val ALWAYS_WEAK = "npc_dota_hero_huskar"

        /** The dearest part, Sacred Relic, is 3400: the player is not waiting for it. */
        const val MUCH_GOLD = 3500

        /** A purchase of so much gold took the buyback. */
        const val SPENT = 500

        /** Seconds between that purchase and the death. */
        const val SPENT_BEFORE = 120

        /** Seconds of the death: a short one is no reason to buy back. */
        const val LONG_DEATH = 40

        /** Dota does not send a taunt, the longest one is a little shorter. */
        const val BAR_LONG = 5

        /** Seconds out of sight: an enemy who was not seen for longer is not a surprise any more. */
        const val MISSING_FROM = 10
        const val MISSING_TO = 180
        const val MANY = 3
        const val RADIANT = 2
        const val DIRE = 3
        const val OVER_RIVER = 1500f
        const val BEND = .2f
        const val NEAR = 1500f
        const val HELP = 3000f
    }
}
