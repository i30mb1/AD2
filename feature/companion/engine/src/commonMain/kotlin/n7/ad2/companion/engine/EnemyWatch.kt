package n7.ad2.companion.engine

/** Who plays against and for how long nobody has seen them. Knows only what the player sees in the game. */
internal class EnemyWatch(private val catalog: Catalog) {

    private class Seen(val hero: Hero) {
        /** Seconds of the game. */
        var at: Int? = null
        var place: MapShare? = null
        var diedAt = 0
        var deadUntil = 0
        var ultimate: Cast? = null
    }

    /** The ultimate that the player saw at the second [at] of the game. */
    private class Cast(val at: Int, val cooldown: Int)

    /** An enemy who has died just now, and where the others stood the moment after it. */
    private class Kill(val victim: Int, val at: Int) {
        val stood = mutableMapOf<String, MapShare>()
    }

    private val enemies = LinkedHashMap<String, Seen>()

    /**
     * Who may be behind the number of a player, Dota does not say it. The mark of the dead one lies on the map for some seconds
     * where the hero fell: the one who walks is alive.
     */
    private val possible = mutableMapOf<Int, MutableSet<String>>()
    private val known = mutableSetOf<GsiKill>()
    private var kills = emptyList<Kill>()
    private val knownBuybacks = mutableSetOf<GsiBuyback>()

    /** The last buyback of every number, seconds of the game: whose it was may become clear later. */
    private val buybacks = mutableMapOf<Int, Int>()
    private var score = 0
    private var theirScore = 0
    private var level = 1

    /**
     * @param isPicking all the heroes are known and the match has not begun
     * @param time seconds of the game
     */
    fun update(packet: GsiPacket, isPicking: Boolean, time: Int) {
        val own = packet.hero?.name
        level = maxOf(1, packet.hero?.level ?: 1)
        if (isPicking) {
            if (enemies.isEmpty()) opponents(packet.minimap, own).forEach(::add)
            return
        }
        packet.minimap.forEach { mark -> if (mark.image == "minimap_herocircle") enemies.remove(mark.unit) }
        // a hero that has just come back is for a moment in the very middle
        val marks = packet.minimap.filter { it.image == "minimap_enemyicon" && it.place != Point(0f, 0f) }.associateBy(GsiMark::unit)
        marks.keys.forEach { name -> if (name != null) add(name) }
        enemies.forEach { (name, seen) ->
            val place = marks[name]?.place?.let { MapShare(it.shareX, it.shareY) }
            // a body may be found later than the hero fell and at another place: only a step before the eyes is life
            val isWalking = place != null && seen.place != null && place != seen.place
            seen.place = place
            if (place == null) return@forEach
            if (time > seen.diedAt + LAST_STEP && isWalking) seen.deadUntil = 0
            seen.at = time
        }
        bury(packet, time)
    }

    private fun bury(packet: GsiPacket, time: Int) {
        val map = packet.map ?: GsiMap()
        val (ours, theirs) = if (packet.player?.team == "dire") map.direScore to map.radiantScore else map.radiantScore to map.direScore
        val fresh = packet.kills.filter(known::add)
        // one of the team may have died in the same moment, and nobody says which of the numbers is his
        val areAllEnemies = fresh.size <= ours - score && theirs == theirScore
        if (ours > score) kills = kills + fresh.filter { areAllEnemies || it.victim in possible }.map { Kill(it.victim, time) }
        score = ours
        theirScore = theirs
        packet.buybacks.filter(knownBuybacks::add).forEach { buyback ->
            buybacks[buyback.player] = time
            // the dead one walks again, so the one who stands still says nothing any more
            kills = kills.filter { it.victim != buyback.player }
        }
        kills = kills.filter { time - it.at < WATCHED }
        if (enemies.size < TEAM) return
        kills.forEach { kill ->
            val names = possible.getOrPut(kill.victim) { enemies.keys.toMutableSet() }
            if (time > kill.at && names.size > 1) {
                enemies.forEach { (name, seen) -> seen.place?.let { if (kill.stood.getOrPut(name) { it } != it) names -= name } }
            }
        }
        repeat(TEAM) {
            possible.forEach { (victim, names) -> names.singleOrNull()?.let { known -> possible.forEach { (other, theirs) -> if (other != victim) theirs -= known } } }
        }
        // a teammate is among the numbers, or a body was taken for a hero: which of them is wrong nobody knows
        if (possible.size > TEAM || possible.values.any { it.isEmpty() }) {
            possible.clear()
            kills = emptyList()
        }
        val (found, unknown) = kills.partition { possible[it.victim]?.size == 1 }
        found.forEach { kill ->
            enemies[possible.getValue(kill.victim).single()]?.run {
                diedAt = kill.at
                deadUntil = kill.at + respawn(level)
            }
        }
        kills = unknown
        buybacks.forEach { (number, at) ->
            possible[number]?.singleOrNull()?.let(enemies::get)?.run { if (at >= diedAt) deadUntil = minOf(deadUntil, at) }
        }
    }

    /** @param time seconds of the game */
    fun show(time: Int): List<Enemy> = enemies.map { (name, seen) ->
        val isDead = time < seen.deadUntil
        val place = seen.place.takeIf { !isDead }
        // after the way back nobody knows where the hero is from that very moment
        val unseen = seen.at?.let { maxOf(0, time - maxOf(it, seen.deadUntil)) }
        Enemy(seen.hero, if (place != null) 0 else unseen, place, isDead, seen.ultimate?.left(time), buybackLeft(name, time))
    }

    private fun buybackLeft(name: String, time: Int): Int? {
        val at = possible.entries.firstOrNull { (_, names) -> names.singleOrNull() == name }?.let { buybacks[it.key] } ?: return null
        return (at + BUYBACK_COOLDOWN - time).takeIf { it > 0 }
    }

    private fun Cast.left(time: Int): Int? = (at + cooldown - time).takeIf { it > -READY }?.coerceIn(0, cooldown)

    /** The player has seen the ultimate of an enemy; said twice at once it was a mistake. Dota does not tell the cooldowns of enemies. */
    fun markUltimate(valve: String, time: Int) {
        val seen = enemies[valve] ?: return
        val cooldown = seen.hero.ultimate?.cooldown ?: return
        val isMistake = seen.ultimate?.let { time - it.at <= MISTAKE } == true
        seen.ultimate = if (isMistake) null else Cast(time, cooldown[ULTIMATE_LEVELS.count { it <= level }.coerceIn(0, cooldown.lastIndex)])
    }

    private fun add(name: String): Seen? = enemies[name] ?: catalog.hero(name)?.let { hero -> Seen(hero).takeIf { enemies.size < TEAM }?.also { enemies[name] = it } }

    /**
     * The screen before the match has the heroes of both teams on the same five places. In the packet the team of the player comes first,
     * it was so for both sides in the recordings; the marks on the map correct it later.
     */
    private fun opponents(marks: List<GsiMark>, own: String?): List<String> {
        val standing = marks.filter { it.unit?.startsWith(HERO) == true && it.place != Point(0f, 0f) }.distinctBy(GsiMark::unit)
        if (standing.size != 2 * TEAM || standing.none { it.unit == own }) return emptyList()
        val places = standing.groupBy(GsiMark::place).values
        if (places.any { it.size != 2 }) return emptyList()
        val side = places.first { pair -> pair.any { it.unit == own } }.indexOfFirst { it.unit == own }
        return standing.filter { mark -> places.any { it[1 - side] === mark } }.mapNotNull(GsiMark::unit)
    }

    private companion object {
        const val HERO = "npc_dota_hero_"
        const val TEAM = 5

        /** Seconds after a kill, nobody comes back sooner. */
        const val WATCHED = 10
        const val LAST_STEP = 3

        const val BUYBACK_COOLDOWN = 480

        /** Seconds for the second tap to take the first one back, later it is another cast. */
        const val MISTAKE = 8

        /** Seconds it is said that the ultimate is there again. */
        const val READY = 20

        /** The second and the third point. The level of an enemy is not known, the one of the player is near. */
        val ULTIMATE_LEVELS = listOf(12, 18)

        /** An enemy of the level of the player is away a little longer: better to be called missing too early than dead too long. */
        fun respawn(level: Int) = minOf(10 + 2 * level, 100)
    }
}
