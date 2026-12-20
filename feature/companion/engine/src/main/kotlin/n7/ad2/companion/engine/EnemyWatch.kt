package n7.ad2.companion.engine

/** Who plays against and for how long nobody has seen them. Knows only what the player sees in the game. */
internal class EnemyWatch(private val catalog: Catalog) {

    private class Seen(val hero: Hero) {
        /** Seconds of the game. */
        var at: Int? = null
        var place: MapShare? = null
        var deadUntil = 0
    }

    /** A kill that is not yet known to be of somebody. */
    private class Kill(val victim: Int, val at: Int)

    private val enemies = LinkedHashMap<String, Seen>()
    private val heroOfPlayer = mutableMapOf<Int, String>()
    private val known = mutableSetOf<GsiKill>()
    private var kills = emptyList<Kill>()
    private var score = 0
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
        packet.minimap.forEach { mark ->
            when (mark.image) {
                "minimap_herocircle" -> enemies.remove(mark.unit)
                "minimap_enemyicon" -> mark.unit?.let(::add)?.let { seen ->
                    // the one who was killed is there for a moment more
                    if (time > (kills.maxOfOrNull(Kill::at) ?: 0) + MOMENT) seen.deadUntil = 0
                    seen.at = time
                }
            }
        }
        enemies.forEach { (name, seen) ->
            seen.place = packet.minimap.firstOrNull { it.image == "minimap_enemyicon" && it.unit == name }?.place?.let { MapShare(it.shareX, it.shareY) }
        }
        bury(packet, time)
    }

    private fun bury(packet: GsiPacket, time: Int) {
        val teamScore = packet.map?.run { if (packet.player?.team == "dire") direScore else radiantScore } ?: 0
        val isOurs = teamScore > score
        score = teamScore
        val fresh = packet.kills.filter(known::add)
        if (isOurs) kills = kills + fresh.map { Kill(it.victim, time) }
        val (ripe, waiting) = kills.partition { time - it.at > MOMENT }
        kills = waiting
        ripe.forEach { kill ->
            val name = heroOfPlayer[kill.victim] ?: enemies.filterValues { it.place == null && it.at in kill.at - MOMENT..kill.at + MOMENT }.keys.singleOrNull()
            val dead = enemies[name] ?: return@forEach
            heroOfPlayer[kill.victim] = dead.hero.valve
            if (dead.place == null) dead.deadUntil = kill.at + respawn(level)
        }
    }

    /** @param time seconds of the game */
    fun show(time: Int): List<Enemy> = enemies.values.map { seen ->
        val isDead = time < seen.deadUntil
        // after the way back nobody knows where the hero is from that very moment
        val unseen = seen.at?.let { maxOf(0, time - maxOf(it, seen.deadUntil)) }
        Enemy(seen.hero, if (seen.place != null) 0 else unseen, seen.place, isDead)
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
        const val MOMENT = 2

        /** An enemy of the level of the player is away a little longer: better to be called missing too early than dead too long. */
        fun respawn(level: Int) = minOf(10 + 2 * level, 100)
    }
}
