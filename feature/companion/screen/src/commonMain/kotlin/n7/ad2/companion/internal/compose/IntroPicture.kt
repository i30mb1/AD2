package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.Part
import n7.ad2.companion.engine.Phase
import n7.ad2.companion.engine.Plate
import n7.ad2.companion.engine.RuneTimer
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.painterResource

/** A monitor with a game and the phone next to it with the live screen, a real one made small. */
@Composable
internal fun IntroPicture(catalog: Catalog, modifier: Modifier) {
    val match = remember(catalog) { demoMatch(catalog) }
    BoxWithConstraints(modifier.clearAndSetSemantics {}, Alignment.Center) {
        val scale = minOf(maxWidth / WIDTH, maxHeight / HEIGHT)
        if (scale < SMALLEST_PICTURE) return@BoxWithConstraints
        // the monitor goes out of the left edge, but not when there is a place for it
        val right = minOf((maxWidth / scale - WIDTH) / 2, MONITOR_OUT)
        Scaled(scale, Modifier.offset(x = right).requiredSize(WIDTH, HEIGHT)) {
            Monitor()
            val frame = RoundedCornerShape(22.dp)
            Box(
                Modifier.offset(x = 178.dp, y = 14.dp)
                    .requiredSize(186.dp, 392.dp)
                    .dropShadow(frame, Shadow(radius = 40.dp, color = Color.Black.copy(alpha = .55f), offset = DpOffset(0.dp, 18.dp)))
                    .background(black, frame)
                    .border(1.dp, Palette.outline, frame),
                Alignment.Center,
            ) {
                Box(Modifier.requiredSize(177.dp, 384.dp).clip(RoundedCornerShape(18.dp))) {
                    Scaled(PHONE_SCALE) {
                        Box(Modifier.requiredSize(390.dp, 844.dp)) {
                            LiveContent(match, legionFigure(), actions = null, insets = WindowInsets(top = 44.dp, bottom = 24.dp)) { LiveHeader(match, onSettings = null) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Monitor() {
    val frame = RoundedCornerShape(12.dp)
    Box(
        Modifier.offset((-96).dp, 86.dp)
            .requiredSize(330.dp, 206.dp)
            .dropShadow(frame, Shadow(radius = 50.dp, color = Color.Black.copy(alpha = .5f), offset = DpOffset(0.dp, 24.dp)))
            .background(Brush.radialGradient(listOf(Color(0xFF7A5A2A), Color(0xFF2A2018))), frame)
            .clip(frame),
    ) {
        Image(painterResource(Res.drawable.companion_art_juggernaut), null, Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset((-26).dp, (-28).dp).size(430.dp))
        Box(Modifier.fillMaxSize().border(6.dp, black, frame))
    }
    Box(Modifier.offset(34.dp, 292.dp).requiredSize(60.dp, 46.dp).background(black))
    Box(Modifier.offset((-6).dp, 336.dp).requiredSize(140.dp, 8.dp).background(black, RoundedCornerShape(4.dp)))
}

/** Everything inside is [scale] times smaller, texts too, and stays sharp. */
@Composable
private fun Scaled(scale: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    CompositionLocalProvider(LocalDensity provides Density(density * scale, fontScale = 1f)) { Box(modifier) { content() } }
}

/** Legion Commander on the way to Black King Bar. */
internal fun demoMatch(catalog: Catalog): LiveMatch = LiveMatch(
    phase = Phase.PLAY,
    hero = catalog.hero("npc_dota_hero_legion_commander"),
    clock = 18 * 60 + 40,
    rune = RuneTimer(RuneTimer.Kind.POWER, seconds = 80),
    plate = demoGoal(catalog),
)

private fun demoGoal(catalog: Catalog): Plate.Goal? {
    val bar = catalog.item("black_king_bar") ?: return null
    val axe = catalog.item("ogre_axe") ?: return null
    val hammer = catalog.item("mithril_hammer") ?: return null
    return Plate.Goal(
        item = bar,
        parts = listOf(Part(axe, axe.cost, isOwned = true), Part(hammer, hammer.cost, isOwned = false), Part(null, bar.recipeCost, isOwned = false)),
        next = 1,
        buy = hammer,
        missingGold = DEMO_MISSING,
        progress = 1f - DEMO_MISSING.toFloat() / hammer.cost,
    )
}

private val black = Color(0xFF0B0A0A)
private val WIDTH = 390.dp
private val HEIGHT = 426.dp

/** How far to the left of the middle the monitor and the phone stand together. */
private val MONITOR_OUT = 61.dp
private const val PHONE_SCALE = .455f
private const val SMALLEST_PICTURE = .35f
private const val DEMO_MISSING = 360
