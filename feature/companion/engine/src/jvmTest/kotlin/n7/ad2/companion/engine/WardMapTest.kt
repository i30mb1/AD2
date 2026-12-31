package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class WardMapTest {

    private val lists = listOf(true, false).flatMap { side -> GamePart.entries.map { part -> "$side $part" to wardMap.of(side, part) } }

    @Test
    fun `every part of the game has enough places for both sides, the most used is the first`() {
        assertThat(wardMap.matches).isAtLeast(300)
        lists.forEach { (name, wards) ->
            assertWithMessage(name).that(wards.size).isIn(15..25)
            assertWithMessage(name).that(wards.map(WardPlace::share)).isInOrder(reverseOrder<Int>())
            wards.forEach { ward ->
                assertWithMessage(name).that(ward.share).isIn(1..100)
                assertWithMessage(name).that(ward.seconds).isIn(1..WardPlace.WHOLE)
            }
        }
    }

    @Test
    fun `nobody wards a fountain`() {
        lists.forEach { (name, wards) ->
            wards.forEach { ward ->
                val nearest = minOf(ward.point.distanceTo(dotaMap.fountainRadiant), ward.point.distanceTo(dotaMap.fountainDire))
                assertWithMessage("$name ${ward.point}").that(nearest).isGreaterThan(3000f)
            }
        }
    }

    @Test
    fun `two marks never stand on one place`() {
        lists.forEach { (name, wards) ->
            wards.forEachIndexed { index, one ->
                wards.drop(index + 1).forEach { assertWithMessage(name).that(one.point.distanceTo(it.point)).isGreaterThan(600f) }
            }
        }
    }

    @Test
    fun `before the horn the sides ward the river, late in the game the jungles`() {
        fun inRiver(part: GamePart) = listOf(true, false).sumOf { side -> wardMap.of(side, part).count { it.areaFor(side) in listOf(WardArea.RIVER, WardArea.TOP_RUNE, WardArea.BOTTOM_RUNE) } }
        assertThat(inRiver(GamePart.BEFORE)).isGreaterThan(2 * inRiver(GamePart.LATER))
    }

    @Test
    fun `a place is named by what is near`() {
        fun area(x: Float, y: Float, isRadiant: Boolean = true) = WardPlace(x, y, share = 10, seconds = 300).areaFor(isRadiant)
        assertThat(area(-1600f, 1500f)).isEqualTo(WardArea.TOP_RUNE)
        assertThat(area(1500f, -1300f)).isEqualTo(WardArea.BOTTOM_RUNE)
        assertThat(area(-200f, 100f)).isEqualTo(WardArea.RIVER)
        assertThat(area(-4352f, -1024f)).isEqualTo(WardArea.OWN_HALF)
        assertThat(area(-4352f, -1024f, isRadiant = false)).isEqualTo(WardArea.ENEMY_HALF)
        assertThat(area(4608f, 768f)).isEqualTo(WardArea.ENEMY_HALF)
        assertThat(area(4608f, 768f, isRadiant = false)).isEqualTo(WardArea.OWN_HALF)
    }

    /** The places are of wards.json, the land under them is seen on companion_map.webp. */
    @Test
    fun `in the side lanes the river turns, so the land of a side goes farther there`() {
        fun area(x: Float, y: Float) = WardPlace(x, y, share = 10, seconds = 300).areaFor(isRadiant = true)
        // the woods and the lane of Radiant at the right, those of Dire at the left
        listOf(5376f to -4864f, 5504f to -5504f, 6784f to -4224f).forEach { (x, y) -> assertWithMessage("$x $y").that(area(x, y)).isEqualTo(WardArea.OWN_HALF) }
        listOf(-6144f to 4992f, -4608f to 4736f).forEach { (x, y) -> assertWithMessage("$x $y").that(area(x, y)).isEqualTo(WardArea.ENEMY_HALF) }
        // the stairs to the water at both ends of the river
        listOf(-4864f to 2176f, 4992f to -2432f).forEach { (x, y) -> assertWithMessage("$x $y").that(area(x, y)).isEqualTo(WardArea.RIVER) }
    }
}
