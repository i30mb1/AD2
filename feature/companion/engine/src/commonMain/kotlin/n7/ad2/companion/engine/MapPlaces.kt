package n7.ad2.companion.engine

import kotlin.math.hypot

/** A place in the units of the packets: zero is the middle of the map, x grows to the right and y to the top. */
data class Point(val x: Float, val y: Float) {

    /** The place on the picture of the map, 0..1 from its left. */
    internal val shareX: Float get() = ((x + HALF_MAP) / (2 * HALF_MAP)).coerceIn(0f, 1f)

    /** 0..1 from the top. */
    internal val shareY: Float get() = ((HALF_MAP - y) / (2 * HALF_MAP)).coerceIn(0f, 1f)

    internal fun distanceTo(other: Point): Float = hypot(x - other.x, y - other.y)

    companion object {
        /** From the middle to the side of the map of [MapShare]; the farthest things of a packet are at 8480. */
        const val HALF_MAP = 8960f
    }
}

/** Places Dota does not send. */
data class MapPlaces(val runeTop: Point, val runeBottom: Point, val fountainRadiant: Point, val fountainDire: Point) {

    internal fun distanceToRune(from: Point): Float = minOf(from.distanceTo(runeTop), from.distanceTo(runeBottom))
}
