package n7.ad2.companion.internal.compose

import android.animation.ValueAnimator
import android.os.PowerManager
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.HeroArt
import n7.ad2.feature.companion.ui.R

/** The light of a scene: three rings of the glow, the rim of the hero and the sparks. */
internal enum class Mood(val near: Color, val middle: Color, val far: Color, val rim: Color, val sparks: Color, val heroFilter: ColorFilter? = null) {
    EMBER(Color(0xFF8A3A1C), Color(0xFF5A2415), Color(0xFF2A1712), Color(0xBFFFA85C), Color(0xFFFF9646)),
    COLD(Color(0xFF44505F), Color(0xFF2A323D), Color(0xFF1A1D23), Color(0x8CB0C8E6), Color(0xFFBED2EB), deadFilter()),
    DAWN(Color(0xFFB8742A), Color(0xFF7A4319), Color(0xFF3A2114), Color(0xCCFFD68C), Color(0xFFFFDC96)),
}

/**
 * Where the hero stands, drawn with Legion Commander: others are made bigger or smaller so that their heads are like hers.
 *
 * @property face where her forehead is on the screen
 * @property width of her picture that comes with the app
 * @property fade she goes out to the bottom between these heights
 * @property left ... and to the left, between these distances from the left edge
 * @property right ... and to the right, null when nothing is there
 * @property sparks they are only above this height: lower are the numbers and the texts
 */
internal data class Placement(
    val face: DpOffset,
    val width: Dp,
    val fade: ClosedRange<Dp>,
    val left: ClosedRange<Dp>,
    val right: ClosedRange<Dp>? = null,
    val glow: Dp = 420.dp,
    val sparks: Dp = fade.endInclusive * .68f,
)

/**
 * The picture of a hero for a scene, the shares in [art] are of its width.
 *
 * @property crop how many times narrower it is than the render of the site
 * @property spread how much farther to the left it may go than [Placement.left]: most heroes are wider than Legion Commander and would be cut
 */
internal class Figure(val painter: Painter, val art: HeroArt, val crop: Float = 1f, val alpha: Float = 1f, val spread: Dp = 0.dp)

/** The render from the site of Valve: before it comes, or with no internet, there is only the glow. */
@Composable
internal fun heroFigure(hero: Hero): Figure = key(hero.valve) {
    val url = RENDERS + hero.valve.removePrefix("npc_dota_hero_") + ".png"
    val context = LocalContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(url).size(coil.size.Size.ORIGINAL).build() }
    val painter = rememberAsyncImagePainter(request)
    val alpha by animateFloatAsState(if (painter.state is AsyncImagePainter.State.Success) 1f else 0f, tween(FADE_MILLIS, easing = EaseOut), label = "hero")
    Figure(painter, hero.art, alpha = alpha, spread = if (hero.valve == LEGION) 0.dp else 80.dp)
}

/** Legion Commander that comes with the app. */
@Composable
internal fun legionFigure(): Figure =
    Figure(painterResource(R.drawable.companion_art_legion), HeroArt(LEGION_FACE_X, LEGION_FACE_Y, LEGION_HEAD), LEGION_CROP)

/** @param shift moves the hero a little from time to time, so that nothing burns into the screen */
@Composable
internal fun Scene(mood: Mood, placement: Placement, figure: Figure?, shift: DpOffset = DpOffset.Zero) {
    Box(Modifier.fillMaxSize().glow(mood, placement)) {
        Sparks(mood.sparks, height = placement.sparks)
        if (figure != null && figure.alpha > 0f) Spacer(Modifier.fillMaxSize().figure(figure, mood, placement, shift))
        Spacer(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(listOf(Color(0x80120D0C), Color(0x00120D0C)), endY = 110.dp.toPx())) })
    }
}

internal fun Modifier.glow(mood: Mood, placement: Placement): Modifier = drawWithCache {
    val center = Offset((placement.face.x + 30.dp).toPx(), (placement.face.y - 30.dp).toPx())
    val brush = Brush.radialGradient(0f to mood.near, .34f to mood.middle, .66f to mood.far, 1f to mood.far.copy(alpha = 0f), center = center, radius = placement.glow.toPx())
    onDrawBehind {
        drawRect(Palette.base)
        drawRect(brush)
    }
}

private class Spark(val x: Float, val y: Float, val length: Float, val alpha: Float, val width: Float, val speed: Float, val phase: Float)

private fun sparks(width: Float, height: Float): List<Spark> {
    val random = Random(SPARKS_SEED)
    // as many for a piece of the screen, whatever its height
    return List((SPARKS * height / SPARKS_HEIGHT).roundToInt().coerceIn(0, 2 * SPARKS)) {
        Spark(
            x = 20f + random.nextFloat() * (width - 30f),
            y = random.nextFloat() * height,
            length = 2f + random.nextFloat() * 4f,
            alpha = .3f + random.nextFloat() * .55f,
            width = 1f + random.nextFloat() * .6f,
            speed = 7f + random.nextFloat() * 15f,
            phase = random.nextFloat() * 6f,
        )
    }
}

/** Sparks that fall slowly over the upper [height] of the place. Only they are drawn again, see [rememberSparkTime] for how often. */
@Composable
internal fun Sparks(color: Color, modifier: Modifier = Modifier, height: Dp = Dp.Unspecified) {
    val time = rememberSparkTime()
    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val fall = if (height.isSpecified) height.value else size.height.toDp().value
            val sparks = sparks(size.width.toDp().value, fall)
            onDrawBehind { sparks.forEach { drawSpark(it, color, time.floatValue, fall) } }
        },
    )
}

private fun DrawScope.drawSpark(spark: Spark, color: Color, time: Float, fall: Float) {
    val y = (spark.y + spark.speed * time) % fall
    val x = spark.x + sin(time * .5f + spark.phase) * SWAY
    // comes out of the dark and goes back into it
    val light = minOf(1f, y / SPARK_FADE, (fall - y) / SPARK_FADE) * (.75f + .25f * sin(time * 1.7f + spark.phase))
    val start = Offset(x.dp.toPx(), y.dp.toPx())
    val end = Offset((x + spark.length * .42f).dp.toPx(), (y - spark.length).dp.toPx())
    drawLine(color.copy(alpha = spark.alpha * light.coerceIn(0f, 1f)), start, end, spark.width.dp.toPx(), StrokeCap.Round)
}

/**
 * Seconds for the sparks. A match is long and the phone may not be charged: some 20 pictures a second, and none at all
 * while the screen is away, the phone saves the battery or the animations of the system are off.
 */
@Composable
private fun rememberSparkTime(): FloatState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycle) {
        val power = context.getSystemService(PowerManager::class.java)
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (ValueAnimator.areAnimatorsEnabled() && !power.isPowerSaveMode) {
                withInfiniteAnimationFrameMillis { time.floatValue += SPARKS_EVERY / 1000f }
                delay(SPARKS_EVERY)
            }
        }
    }
    return time
}

private fun Modifier.figure(figure: Figure, mood: Mood, placement: Placement, shift: DpOffset): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
    alpha = figure.alpha
}.drawWithCache {
    val source = figure.painter.intrinsicSize
    // the hero has changed and the new picture is still on its way
    if (source.isUnspecified || source.isEmpty()) return@drawWithCache onDrawBehind {}
    val scale = (LEGION_HEAD / figure.art.headHeight).coerceIn(SMALLEST, BIGGEST)
    val width = placement.width.toPx() * scale * LEGION_CROP / figure.crop
    val picture = Size(width, width * source.height / source.width)
    val left = (placement.face.x + shift.x + placement.width * FACE_RIGHT).toPx() - figure.art.faceX * width
    val top = (placement.face.y + shift.y + placement.width * FACE_DOWN).toPx() - figure.art.faceY * width
    val rim = ColorFilter.tint(mood.rim)
    val masks = listOfNotNull(
        Brush.verticalGradient(listOf(Color.Black, Color.Transparent), placement.fade.start.toPx(), placement.fade.endInclusive.toPx()),
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), (placement.left.start - figure.spread).toPx(), placement.left.endInclusive.toPx()),
        placement.right?.let { Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), it.start.toPx(), it.endInclusive.toPx()) },
    )
    onDrawBehind {
        with(figure.painter) {
            // a thin light from the right and from above, as in the portraits of the game
            translate(left + 1.5.dp.toPx(), top - 1.dp.toPx()) { draw(picture, colorFilter = rim) }
            translate(left, top) { draw(picture, colorFilter = mood.heroFilter) }
        }
        masks.forEach { drawRect(it, blendMode = BlendMode.DstIn) }
    }
}

internal val warmLight = Color(0xFF4A2A1A)

/** The background of the pages with text. */
internal fun Modifier.quiet(light: Color = warmLight): Modifier = drawWithCache {
    val base = Brush.verticalGradient(listOf(Color(0xFF171413), Color(0xFF121112)))
    val center = Offset(size.width * .7f, -60.dp.toPx())
    val radius = maxOf(520.dp.toPx(), size.width * .8f)
    val glow = Brush.radialGradient(listOf(light, light.copy(alpha = 0f)), center, radius)
    onDrawBehind {
        drawRect(base)
        scale(1f, 300f / 520f, pivot = center) { drawCircle(glow, radius, center) }
    }
}

/** A dead hero: almost no colour, darker, harder. */
private fun deadFilter(): ColorFilter {
    val contrast = 1.12f
    val gain = .78f * contrast
    val offset = 255f * (1f - contrast) / 2f
    val matrix = ColorMatrix(
        floatArrayOf(
            gain, 0f, 0f, 0f, offset,
            0f, gain, 0f, 0f, offset,
            0f, 0f, gain, 0f, offset,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    matrix *= ColorMatrix().apply { setToSaturation(.08f) }
    return ColorFilter.colorMatrix(matrix)
}

/** Her weapon is on the left, where the numbers are: she keeps the edge she has in the design. */
private const val LEGION = "npc_dota_hero_legion_commander"
private const val RENDERS = "https://cdn.cloudflare.steamstatic.com/apps/dota2/videos/dota_react/heroes/renders/"

/** [HeroArt.headHeight] of Legion Commander, and the middle of her face on the picture that comes with the app. */
private const val LEGION_HEAD = .12f
private const val LEGION_FACE_X = .506f
private const val LEGION_FACE_Y = .376f

/** Her picture in the app has no empty edges: it is this much narrower than the render. */
private const val LEGION_CROP = 1440f / 1092f

/** The design has her forehead at [Placement.face], [HeroArt] has the middle of the face: the way between them as a share of the width. */
private const val FACE_RIGHT = LEGION_FACE_X - .494f
private const val FACE_DOWN = LEGION_FACE_Y - .3375f
private const val SMALLEST = .7f
private const val BIGGEST = 1.5f
private const val FADE_MILLIS = 280
private const val SPARKS = 26
private const val SPARKS_SEED = 4
private const val SPARKS_EVERY = 50L
private const val SPARK_FADE = 50f
private const val SWAY = 7f
private const val SPARKS_HEIGHT = 280f
