package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.feature.companion.ui.R

/** The whole map with the numbers of the deaths on it; the base of the player is green. */
@Composable
internal fun DeathMap(deaths: List<StoryDeath>, isRadiant: Boolean, modifier: Modifier = Modifier) {
    val words = stringResource(R.string.companion_death_map)
    BoxWithConstraints(modifier.aspectRatio(1f).clearAndSetSemantics { contentDescription = words }) {
        val side = maxWidth
        val apart = NUMBER / side
        val places = remember(deaths, apart) { spread(deaths.map { death -> death.place?.let { Offset(it.x, it.y) } }, apart * TOUCHING, apart / 2) }
        Canvas(Modifier.fillMaxSize()) { scale(size.width / MAP, pivot = Offset.Zero) { drawMap(isRadiant) } }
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
    Box(modifier.size(NUMBER).background(Palette.red, CircleShape).border(2.dp, Palette.base, CircleShape), Alignment.Center) { Number("$number", 17) }
}

private fun DrawScope.drawMap(isRadiant: Boolean) {
    val corner = CornerRadius(18f)
    val ground = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, Size(MAP, MAP)), corner)) }
    drawPath(ground, Brush.linearGradient(listOf(Color(0xFF2B3324), Color(0xFF33261F)), Offset(0f, MAP), Offset(MAP, 0f)))
    clipPath(ground) {
        val river = Path().apply {
            moveTo(20f, 50f)
            cubicTo(70f, 80f, 100f, 112f, 150f, 150f)
            cubicTo(195f, 184f, 225f, 215f, 285f, 245f)
        }
        drawPath(river, Color(0xFF3E8FD0).copy(alpha = .45f), style = Stroke(22f, cap = StrokeCap.Round))
        val lane = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val lanes = Path().apply {
            moveTo(36f, 250f)
            lineTo(36f, 60f)
            quadraticTo(36f, 36f, 60f, 36f)
            lineTo(250f, 36f)
            moveTo(50f, 264f)
            lineTo(240f, 264f)
            quadraticTo(264f, 264f, 264f, 240f)
            lineTo(264f, 50f)
            moveTo(50f, 250f)
            lineTo(250f, 50f)
        }
        drawPath(lanes, Color(0xFFFFE2BE).copy(alpha = .13f), style = lane)
        drawBase(Offset(0f, MAP), if (isRadiant) Palette.green else Palette.red)
        drawBase(Offset(MAP, 0f), if (isRadiant) Palette.red else Palette.green)
    }
    drawRoundRect(Palette.hair, size = Size(MAP, MAP), cornerRadius = corner, style = Stroke(1f))
}

private fun DrawScope.drawBase(corner: Offset, color: Color) = drawCircle(
    Brush.radialGradient(0f to color.copy(alpha = .75f), .55f to color.copy(alpha = .3f), 1f to Color.Transparent, center = corner, radius = BASE),
    BASE,
    corner,
)

/** The side of the drawing, everything in it is in these units. */
private const val MAP = 300f
private const val BASE = 84f
private val NUMBER = 28.dp

/** A little of one mark may lie under another. */
private const val TOUCHING = .8f
private const val PASSES = 60
