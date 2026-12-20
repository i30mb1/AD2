package n7.ad2.companion.engine

import kotlin.math.hypot
import kotlinx.serialization.Serializable

/**
 * Where everybody was during a match: the map can go back and forth along it.
 *
 * @property from seconds on the clock of the first place of every hero
 * @property heroes the player is the first
 * @property kills seconds on the clock when the player killed a hero
 */
@Serializable
class MatchReplay(val from: Int, val heroes: List<ReplayHero>, val buildings: List<ReplayBuilding>, val kills: List<Int>) {

    val until: Int get() = from + (heroes.first().places.size - 1) * STEP

    /** null when nobody has seen the hero at that moment. */
    fun place(hero: ReplayHero, clock: Float): MapShare? {
        val step = (clock - from) / STEP
        val index = step.toInt()
        val here = hero.at(index) ?: return null
        val next = hero.at(index + 1) ?: return here
        val part = step - index
        // a teleport or the way back to life: nobody flies over the map
        if (isJump(here, next)) return if (part < .5f) here else next
        return MapShare(here.x + (next.x - here.x) * part, here.y + (next.y - here.y) * part)
    }

    /** The way of the hero in pieces: a new one begins after every jump and after every time out of sight. */
    fun way(hero: ReplayHero, since: Float, clock: Float): List<List<MapShare>> {
        val pieces = mutableListOf<MutableList<MapShare>>()
        val indices = maxOf(0, ((since - from) / STEP).toInt())..((clock - from) / STEP).toInt()
        var last: MapShare? = null
        for (place in indices.map(hero::at) + place(hero, clock)) {
            if (place != null) if (last == null || isJump(last, place)) pieces += mutableListOf(place) else pieces.last() += place
            last = place
        }
        return pieces
    }

    private fun isJump(from: MapShare, to: MapShare) = hypot(to.x - from.x, to.y - from.y) > JUMP

    companion object {
        /** Seconds between two places. */
        const val STEP = 2

        /** Farther than anybody walks in a step, a part of the map. */
        private const val JUMP = .11f
    }
}

/** @property places one number for every step, [OUT_OF_SIGHT] when the hero was not on the map of the player */
@Serializable
class ReplayHero(val valve: String, val side: ReplaySide, val places: IntArray) {

    internal fun at(index: Int): MapShare? = places.getOrNull(index)?.takeIf { it != OUT_OF_SIGHT }?.let(::unpack)

    companion object {
        const val OUT_OF_SIGHT = -1
    }
}

@Serializable
enum class ReplaySide { PLAYER, ALLY, ENEMY }

/**
 * @property fellAt seconds on the clock, null - it stood as long as the phone looked
 * @property isFallSeen false - it was gone when the phone came back after a while, nobody knows the moment
 */
@Serializable
data class ReplayBuilding(val kind: BuildingKind, val place: MapShare, val isOwn: Boolean, val fellAt: Int?, val isFallSeen: Boolean = true)

@Serializable
enum class BuildingKind { TOWER, BARRACKS, ANCIENT }

/** A place in one number: the file is small and the phone keeps thousands of them. */
internal fun pack(place: MapShare): Int = (place.x * GRID).toInt() * (GRID + 1) + (place.y * GRID).toInt()

internal fun unpack(place: Int) = MapShare((place / (GRID + 1)).toFloat() / GRID, (place % (GRID + 1)).toFloat() / GRID)

private const val GRID = 1023
