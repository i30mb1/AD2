package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.Point
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.feature.companion.ui.R

/** The minimap of the game with the numbers of the deaths on it. */
@Composable
internal fun DeathMap(deaths: List<StoryDeath>, isRadiant: Boolean, modifier: Modifier = Modifier) {
    val words = stringResource(R.string.companion_death_map)
    BoxWithConstraints(modifier.aspectRatio(1f).clearAndSetSemantics { contentDescription = words }) {
        val side = maxWidth
        val apart = NUMBER / side
        val places = remember(deaths, apart) { spread(deaths.map { death -> death.place?.let(::onPicture) }, apart * TOUCHING, apart / 2) }
        val shape = RoundedCornerShape(18.dp)
        // quieter than in the game, the marks have to be seen first
        Image(painterResource(R.drawable.companion_map), null, Modifier.fillMaxSize().clip(shape).border(1.dp, Palette.hair, shape), contentScale = ContentScale.Crop, colorFilter = quiet)
        val corner = if (isRadiant) Alignment.BottomStart else Alignment.TopEnd
        Body(stringResource(R.string.companion_own_base), 13, Modifier.align(corner).padding(10.dp).background(Palette.base.copy(alpha = .75f), CircleShape).padding(horizontal = 10.dp, vertical = 3.dp), weight = FontWeight.Medium)
        places.forEachIndexed { index, place ->
            if (place != null) DeathNumber(index + 1, Modifier.offset(side * place.x - NUMBER / 2, side * place.y - NUMBER / 2))
        }
    }
}

/** Moves the marks that lie on each other apart, so that every number is seen; [edge] is how close to the side of the map they may be. */
internal fun spread(places: List<Offset?>, distance: Float, edge: Float): List<Offset?> {
    val moved = places.map { place -> place?.let { Offset(it.x.coerceIn(edge, 1 - edge), it.y.coerceIn(edge, 1 - edge)) } }.toMutableList()
    repeat(PASSES) {
        for (one in moved.indices) for (other in one + 1..moved.lastIndex) {
            val from = moved[one] ?: continue
            val to = moved[other] ?: continue
            val between = to - from
            val gap = distance - between.getDistance()
            if (gap <= 0f) continue
            // two on the same spot go to different sides, every pair to its own
            val way = if (between.getDistance() > 0f) between / between.getDistance() else Offset(cos(other.toFloat()), sin(other.toFloat()))
            moved[one] = (from - way * (gap / 2)).let { Offset(it.x.coerceIn(edge, 1 - edge), it.y.coerceIn(edge, 1 - edge)) }
            moved[other] = (to + way * (gap / 2)).let { Offset(it.x.coerceIn(edge, 1 - edge), it.y.coerceIn(edge, 1 - edge)) }
        }
    }
    return moved
}

@Composable
internal fun DeathNumber(number: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(NUMBER).background(Palette.red, CircleShape).border(2.dp, Palette.ink, CircleShape), Alignment.Center) { Number("$number", 17) }
}

/** The picture is a little smaller than the map of the engine: build_map.py says by how much. */
internal fun onPicture(place: MapShare): Offset = Offset((place.x - .5f) * MAP_OVER_PICTURE + .5f, (place.y - .5f) * MAP_OVER_PICTURE + .5f)

private const val HALF_PICTURE = 8362f
private const val MAP_OVER_PICTURE = Point.HALF_MAP / HALF_PICTURE
private val quiet = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(.7f)
        timesAssign(ColorMatrix().apply { setToScale(.72f, .68f, .66f, 1f) })
    },
)
private val NUMBER = 28.dp

/** A little of one mark may lie under another. */
private const val TOUCHING = .8f
private const val PASSES = 60
