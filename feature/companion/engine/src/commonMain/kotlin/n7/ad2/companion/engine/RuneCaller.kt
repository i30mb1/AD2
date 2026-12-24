package n7.ad2.companion.engine

/** Decides when to call the player to a power rune. A player who does not come twice in a row is left alone to the end of the match. */
internal class RuneCaller(private val places: MapPlaces) {

    private var called: Int? = null
    private var isAnswerKnown = true
    private var ignored = 0

    /** The spot to call to at this moment, null when there is nothing to call for. */
    fun spotFor(clock: Int, hero: Point, healthPercent: Int, allies: List<Point>): RuneSpot? {
        val time = runeTime(clock)
        val seconds = time - clock
        if (seconds !in CALL_WINDOW || !isPowerRune(time) || time == called || ignored >= MAX_IGNORED || healthPercent <= MIN_HEALTH) return null
        val (spot, place) = listOf(RuneSpot.TOP to places.runeTop, RuneSpot.BOTTOM to places.runeBottom).minBy { (_, place) -> hero.distanceTo(place) }
        val distance = hero.distanceTo(place)
        return spot.takeIf { canReachRune(distance, seconds) && allies.none { it.distanceTo(place) < distance } }
    }

    fun onCalled(clock: Int) {
        called = runeTime(clock)
        isAnswerKnown = false
    }

    /** Looks whether the player came, [hero] is null when it can not be told: dead or no place in the packet. */
    fun look(clock: Int, hero: Point?) {
        val time = called ?: return
        if (isAnswerKnown || clock < time) return
        isAnswerKnown = true
        if (hero == null || clock - time > LATE) return
        ignored = if (places.distanceToRune(hero) > AT_RUNE) ignored + 1 else 0
    }

    private companion object {
        val CALL_WINDOW = 5..15
        const val MIN_HEALTH = 40
        const val MAX_IGNORED = 2
        const val LATE = 10
    }
}
