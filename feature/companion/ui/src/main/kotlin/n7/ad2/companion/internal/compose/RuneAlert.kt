package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil.compose.AsyncImage
import n7.ad2.companion.engine.Enemy
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.RuneSpot
import n7.ad2.companion.engine.Signal

/** Colours that are nowhere else on the phone, so that the corner of an eye is enough. */
private class AlertColors(val rings: List<Color>, val ink: Color, val ground: Color)

private val lightAlert = AlertColors(listOf(Color(0xFFCDE8FF), Color(0xFF8CC3F0), Color(0xFF6FB0E6)), Color(0xFF0B2138), Color.White.copy(alpha = .3f))
private val darkAlert = AlertColors(listOf(Color(0xFF2A638F), Color(0xFF163E5E), Color(0xFF0B2138)), Color(0xFFCDE8FF), Color.White.copy(alpha = .1f))

/** The hero is near a power rune and it is time to go. */
@Composable
internal fun RuneAlert(signal: Signal.Rune, hero: Hero?, enemies: List<Enemy> = emptyList()) {
    val colors = if (isSystemInDarkTheme()) darkAlert else lightAlert
    val words = runeWords(signal.spot)
    // it takes the touches, the buttons under it are not seen
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}.alertGlow(colors).safeDrawingPadding(), Alignment.Center) {
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            if (maxWidth >= 600.dp && maxHeight < 600.dp) {
                val scale = minOf(1f, maxWidth / 820.dp, maxHeight / 230.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(30.dp * scale), verticalAlignment = Alignment.CenterVertically) {
                    RuneMap(signal, hero, enemies, colors, 190.dp * scale)
                    AlertTime(signal.seconds, 168 * scale, colors.ink)
                    Words(words, 42 * scale, colors.ink, TextAlign.Start)
                }
            } else {
                // the size of a phone, smaller in a split screen and bigger on a tablet
                val scale = maxOf(minOf(1f, maxWidth / 340.dp, maxHeight / 560.dp), minOf(1.5f, maxWidth / 560.dp, maxHeight / 800.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp * scale)) {
                    RuneMap(signal, hero, enemies, colors, 200.dp * scale)
                    Spacer(Modifier.height(22.dp * scale))
                    AlertTime(signal.seconds, 190 * scale, colors.ink)
                    Words(words, 44 * scale, colors.ink, TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun AlertTime(seconds: Int, size: Float, color: Color) = Number(clockText(seconds), size.toInt(), color = color, letterSpacing = (-.03).em)

@Composable
private fun Words(text: String, size: Float, color: Color, align: TextAlign) {
    BasicText(text, style = numberStyle(size.toInt(), color, lineHeight = (size * 1.1f).toInt()).copy(textAlign = align))
}

private fun Modifier.alertGlow(colors: AlertColors): Modifier = drawWithCache {
    val center = Offset(size.width / 2, size.height * if (size.width > size.height) .4f else .34f)
    val (near, middle, far) = colors.rings
    val brush = Brush.radialGradient(0f to near, .6f to middle, 1f to far, center = center, radius = maxOf(420.dp.toPx(), size.minDimension * .8f))
    onDrawBehind { drawRect(brush) }
}

/** The river with both places of the rune, the hero and the way to the one to check, and the enemies that are seen there. */
@Composable
private fun RuneMap(signal: Signal.Rune, hero: Hero?, enemies: List<Enemy>, colors: AlertColors, side: Dp) {
    val place = heroOnMap(signal)
    val face = side * .25f
    fun Modifier.at(place: Offset, face: Dp, ring: Color) = offset(side * (place.x / MAP) - face / 2, side * (place.y / MAP) - face / 2).size(face)
        .background(ring, CircleShape).border(2.dp, ring, CircleShape).clip(CircleShape)
    Box(Modifier.size(side)) {
        Canvas(Modifier.fillMaxSize()) {
            withTransform({ scale(size.width / MAP, size.height / MAP, Offset.Zero) }) { drawRiver(signal.spot, place, colors) }
        }
        enemies.forEach { enemy ->
            val there = enemy.place?.let { onRiver(it.x, it.y) }?.takeIf { it.x in ON_PICTURE && it.y in ON_PICTURE } ?: return@forEach
            AsyncImage(heroPicture(enemy.hero), enemy.hero.name, Modifier.at(there, face * .8f, Palette.red), contentScale = ContentScale.Crop)
        }
        val picture = Modifier.at(place, face, colors.ink)
        if (hero != null) AsyncImage(heroPicture(hero), null, picture, contentScale = ContentScale.Crop) else Box(picture)
    }
}

private fun DrawScope.drawRiver(spot: RuneSpot, hero: Offset, colors: AlertColors) {
    val ground = Path().apply { addRoundRect(RoundRect(Rect(Offset(EDGE, EDGE), Size(MAP - 2 * EDGE, MAP - 2 * EDGE)), CornerRadius(30f))) }
    val river = Path().apply {
        moveTo(-6f, 22f)
        cubicTo(40f, 50f, 62f, 74f, 100f, 100f)
        cubicTo(138f, 126f, 164f, 150f, 208f, 180f)
    }
    val target = spot.onMap()
    val other = (if (spot == RuneSpot.TOP) RuneSpot.BOTTOM else RuneSpot.TOP).onMap()
    drawPath(ground, colors.ground)
    clipPath(ground) { drawPath(river, Color(0xFF3E8FD0).copy(alpha = .5f), style = Stroke(24f)) }
    drawCircle(colors.ink.copy(alpha = .5f), 10f, other, style = Stroke(3.5f))
    drawLine(colors.ink, hero, target, 4f, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(.1f, 9f)))
    drawCircle(colors.ink.copy(alpha = .14f), 21f, target)
    drawCircle(colors.ink, 12f, target)
}

private fun RuneSpot.onMap() = if (this == RuneSpot.TOP) Offset(66f, 76f) else Offset(142f, 130f)

internal fun heroOnMap(signal: Signal.Rune): Offset {
    val inside = FACE_ROOM..MAP - FACE_ROOM
    return onRiver(signal.heroX, signal.heroY).let { Offset(it.x.coerceIn(inside), it.y.coerceIn(inside)) }
}

/** The picture shows the river closer than the whole map: a place is taken from the two runes, which are where they are in the game. */
private fun onRiver(x: Float, y: Float): Offset {
    val top = RuneSpot.TOP.onMap()
    val bottom = RuneSpot.BOTTOM.onMap()
    fun between(value: Float, from: Float, to: Float, start: Float, end: Float) = start + (value - from) / (to - from) * (end - start)
    return Offset(between(x, TOP_RUNE.x, BOTTOM_RUNE.x, top.x, bottom.x), between(y, TOP_RUNE.y, BOTTOM_RUNE.y, top.y, bottom.y))
}

/** The side of the drawing, everything in it is in these units. */
private const val MAP = 200f
private const val EDGE = 4f
private const val FACE_ROOM = 30f
private val ON_PICTURE = 10f..MAP - 10f

/** The runes on the whole map of patch 7.42, in the shares of [Signal.Rune.heroX] and [Signal.Rune.heroY]. */
private val TOP_RUNE = Offset(.4085f, .438f)
private val BOTTOM_RUNE = Offset(.566f, .568f)
