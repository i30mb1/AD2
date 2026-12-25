package n7.ad2.games.internal.games.mid

import com.google.common.truth.Truth.assertWithMessage
import n7.ad2.games.internal.games.mid.compose.COOP_ASIDE
import n7.ad2.games.internal.games.mid.compose.FieldMapping
import org.junit.Test

/** The lane is drawn for a phone that stands; it must be played on one that lies and on an iPad too. */
internal class MidFieldTest {

    // the field in dp: upright it is between the header and the hint, on its side they stand beside it
    private val fields = listOf(369f to 620f, 720f to 940f, 1008f to 1180f, 776f to 690f, 410f to 348f, 388f to 330f, 316f to 288f, 809f to 696f, 856f to 772f, 1052f to 984f)

    @Test
    fun `both heroes and every creep that fights are on the field whole`() {
        val creeps = LaneSim(seed = 4).creeps.map { "${it.side} ${it.type}" to it.slot to it.type.size * CREEP / 2 }
        // together both heroes stand on the side of Radiant
        val together = listOf(-COOP_ASIDE, COOP_ASIDE).map { "a hero of two" to LaneSim.heroPoint(Side.RADIANT).copy(aside = it) to HERO / 2 }
        val heroes = Side.entries.map { "the hero of $it" to LaneSim.heroPoint(it) to HERO / 2 }
        for ((width, height) in fields) {
            for (flipped in listOf(false, true)) {
                val mapping = FieldMapping(width, height, flipped)
                (creeps + heroes + together.takeUnless { flipped }.orEmpty()).forEach { (who, half) ->
                    val (name, point) = who
                    val at = mapping.screen(point)
                    assertWithMessage("$name on $width x $height at $at").that(at.x in half..width - half && at.y in half..height - half).isTrue()
                }
            }
        }
    }

    @Test
    fun `my hero is nearer to me - below on a standing field, on the left of a lying one`() {
        for ((width, height) in fields) {
            for (side in Side.entries) {
                val mapping = FieldMapping(width, height, flipped = side == Side.DIRE)
                val mine = mapping.screen(LaneSim.heroPoint(side))
                val other = mapping.screen(LaneSim.heroPoint(side.enemy))
                val isNearer = if (width > height) mine.x < other.x else mine.y > other.y
                assertWithMessage("$side on $width x $height: $mine and $other").that(isNearer).isTrue()
            }
        }
    }

    private companion object {
        const val CREEP = 42f
        const val HERO = 46f
    }
}
