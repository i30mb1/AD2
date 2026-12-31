package n7.ad2.companion.engine

import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** When a ward was placed, by the clock of the game: before the horn, before the 10th, the 20th and the 35th minute, later. */
@Serializable
enum class GamePart { BEFORE, TO_10, TO_20, TO_35, LATER }

/** Where a place is, for those who do not see the map. */
enum class WardArea { TOP_RUNE, BOTTOM_RUNE, RIVER, OWN_HALF, ENEMY_HALF }

/**
 * A place where the professionals often put observer wards.
 *
 * @property share in how many matches of a hundred the side had a ward here
 * @property seconds how long half of the wards stood here at least, [WHOLE] - they were not found
 */
@Serializable
data class WardPlace(private val x: Float, private val y: Float, val share: Int, val seconds: Int) {

    internal val point get() = Point(x, y)

    val place get() = MapShare(point.shareX, point.shareY)

    /** @param isRadiant whose ward it is */
    fun areaFor(isRadiant: Boolean): WardArea = when {
        point.distanceTo(dotaMap.runeTop) < NEAR -> WardArea.TOP_RUNE
        point.distanceTo(dotaMap.runeBottom) < NEAR -> WardArea.BOTTOM_RUNE
        abs(y - riverAt(x)) < NEAR -> WardArea.RIVER
        (y < riverAt(x)) == isRadiant -> WardArea.OWN_HALF
        else -> WardArea.ENEMY_HALF
    }

    companion object {
        /** An observer ward goes away by itself after six minutes. */
        const val WHOLE = 360

        /** From a rune, and up or down from the middle of the river. */
        private const val NEAR = 1200f

        /** The middle of the river from the left to the right, its ends are taken from companion_map.webp: in the side lanes it turns and goes level. */
        private val river = listOf(Point(-4700f, 3000f), dotaMap.runeTop, dotaMap.runeBottom, Point(4600f, -2900f))

        private fun riverAt(x: Float): Float {
            val inside = x.coerceIn(river.first().x, river.last().x)
            val (from, to) = river.zipWithNext().first { (_, to) -> inside <= to.x }
            return from.y + (to.y - from.y) * (inside - from.x) / (to.x - from.x)
        }
    }
}

/**
 * Statistics of past matches of professionals, it knows nothing about the match that is played now.
 *
 * @property patch the last one that has changed the map
 */
@Serializable
class WardMap(val patch: String, val matches: Int, private val radiant: Map<GamePart, List<WardPlace>>, private val dire: Map<GamePart, List<WardPlace>>) {

    /** The most used places are the first. */
    fun of(isRadiant: Boolean, part: GamePart): List<WardPlace> = (if (isRadiant) radiant else dire).getValue(part)
}

/** Made by build_wards.py of feature/companion/tools. */
val wardMap: WardMap by lazy { Json.decodeFromString(readResource("wards")) }
