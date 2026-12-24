package n7.ad2.companion.engine

/** Goes through the packets of one match again, after it, and writes down where everybody was. */
class ReplayTeller(private val catalog: Catalog) {

    private class Row(val side: ReplaySide) {
        val places = mutableListOf<Int>()

        /** The first place of a step stays. */
        fun set(step: Int, place: MapShare) {
            while (places.size <= step) places += ReplayHero.OUT_OF_SIGHT
            if (places[step] == ReplayHero.OUT_OF_SIGHT) places[step] = pack(place)
        }
    }

    private class Building(val kind: BuildingKind, val isOwn: Boolean) {
        var missingSince: Int? = null
        var isFallSeen = true
    }

    private val enemies = EnemyWatch(catalog)
    private val rows = LinkedHashMap<String, Row>()
    private val buildings = LinkedHashMap<Point, Building>()

    /** Friends who are dead and where they fell: the mark of a friend lies there until he is back. */
    private val fallen = mutableMapOf<String, Point>()
    private val kills = mutableListOf<Int>()
    private var from: Int? = null
    private var step = 0
    private var score: Int? = null

    /** The step with the last map: not every packet has it. */
    private var mapStep: Int? = null

    fun add(packet: GsiPacket) {
        val map = packet.map ?: return
        val time = map.gameTime ?: 0
        val isStrategy = map.state == "DOTA_GAMERULES_STATE_STRATEGY_TIME"
        val isOn = map.state == "DOTA_GAMERULES_STATE_PRE_GAME" || map.state == "DOTA_GAMERULES_STATE_GAME_IN_PROGRESS"
        if (isStrategy || isOn) enemies.update(packet, isStrategy, time)
        val clock = map.clock ?: return
        val hero = packet.hero ?: return
        val place = hero.place ?: return
        val name = hero.name ?: return
        if (!isOn) return
        val start = from ?: clock.also { from = it }
        val now = (clock - start) / MatchReplay.STEP
        if (clock < start || now < step || now > LONGEST) return
        val isAway = now - step > LATE
        step = now
        rows.getOrPut(name) { Row(ReplaySide.PLAYER) }.set(now, place.share)
        val bodies = packet.minimap.filter { it.image == "minimap_death" }.map(GsiMark::place)
        packet.minimap.filter { it.isHero && it.team == packet.ownTeam && it.unit != name && it.place != Point(0f, 0f) }.forEach { mark ->
            val friend = mark.unit ?: return@forEach
            if (bodies.any { it.distanceTo(mark.place) < BODY }) fallen[friend] = mark.place
            if (fallen[friend] == mark.place) return@forEach
            fallen -= friend
            row(friend, ReplaySide.ALLY)?.set(now, mark.place.share)
        }
        enemies.show(time).forEach { enemy -> enemy.place?.let { row(enemy.hero.valve, ReplaySide.ENEMY)?.set(now, it) } }
        build(packet, clock)
        val known = score
        score = packet.player?.kills ?: known
        if (known != null && !isAway) repeat((score ?: 0) - known) { kills += clock }
    }

    /**
     * null when there was nothing to see.
     *
     * @param isWin null - nobody knows how the match ended, or it is not over
     */
    fun tell(isWin: Boolean? = null): MatchReplay? {
        val start = from ?: return null
        val heroes = rows.entries.sortedBy { it.value.side }.map { (valve, row) ->
            while (row.places.size <= step) row.places += ReplayHero.OUT_OF_SIGHT
            ReplayHero(valve, row.side, row.places.toIntArray())
        }
        val silent = (0..step).filter { index -> heroes.all { it.places[index] == ReplayHero.OUT_OF_SIGHT } }
        heroes.forEach { it.places.bridge(silent) }
        // the packet in which the ancient is gone is already about the result and is not in the recording
        val end = start + step * MatchReplay.STEP
        return MatchReplay(start, heroes, buildings.map { (place, it) -> ReplayBuilding(it.kind, place.share, it.isOwn, it.missingSince ?: end.takeIf { _ -> it.kind == BuildingKind.ANCIENT && isWin == !it.isOwn }, it.isFallSeen) }, kills)
    }

    /** Illusions and other units with a mark of a hero are not in the catalog. */
    private fun row(valve: String, side: ReplaySide): Row? = rows[valve]?.takeIf { it.side == side } ?: if (valve in rows || catalog.hero(valve) == null) null else Row(side).also { rows[valve] = it }

    /** A building that is gone has no mark any more, on both sides. */
    private fun build(packet: GsiPacket, clock: Int) {
        val marks = packet.minimap.mapNotNull { mark -> mark.building?.let { mark.place to Building(it, mark.team == packet.ownTeam) } }.toMap()
        if (marks.isEmpty()) return
        val isSeen = step - (mapStep ?: step) <= LATE
        mapStep = step
        marks.forEach { (place, building) -> buildings.getOrPut(place) { building }.missingSince = null }
        buildings.forEach { (place, building) ->
            if (place in marks || building.missingSince != null) return@forEach
            building.missingSince = clock
            building.isFallSeen = isSeen
        }
    }

    private val GsiMark.building
        get() = when {
            image == null -> null
            image.startsWith("minimap_tower") -> BuildingKind.TOWER
            image.startsWith("minimap_racks") -> BuildingKind.BARRACKS
            image == "minimap_ancient" -> BuildingKind.ANCIENT
            else -> null
        }

    private val GsiPacket.ownTeam get() = if (player?.team == "dire") DIRE else RADIANT

    private val Point.share get() = MapShare(shareX, shareY)

    /** Fills short silences: the packets came late, the heroes have walked on. */
    private fun IntArray.bridge(silent: List<Int>) {
        var first = 0
        while (first < silent.size) {
            var last = first
            while (last + 1 < silent.size && silent[last + 1] == silent[last] + 1) last++
            val before = silent[first] - 1
            val after = silent[last] + 1
            if (after - before <= LATE && before >= 0 && after < size && this[before] != ReplayHero.OUT_OF_SIGHT && this[after] != ReplayHero.OUT_OF_SIGHT) {
                val start = unpack(this[before])
                val end = unpack(this[after])
                for (index in before + 1..<after) {
                    val part = (index - before).toFloat() / (after - before)
                    this[index] = pack(MapShare(start.x + (end.x - start.x) * part, start.y + (end.y - start.y) * part))
                }
            }
            first = last + 1
        }
    }

    private companion object {
        const val RADIANT = 2
        const val DIRE = 3

        /** The mark of a death lies this near to the mark of the hero, in units of the game. */
        const val BODY = 10f

        /** Steps without a packet that are not a hole yet. */
        const val LATE = 6

        /** Steps in four hours: a clock that went mad must not eat the memory. */
        const val LONGEST = 4 * 3600 / MatchReplay.STEP
    }
}
