package n7.ad2.companion.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.Item
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.Picture
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

internal val plateShape = RoundedCornerShape(22.dp)
internal val rowShape = RoundedCornerShape(12.dp)
private val buttonShape = RoundedCornerShape(28.dp)

/** A page with text does not get wider than this, whatever the window. */
internal val pageWidth = 560.dp

/** Bars, cutouts and the keyboard, and some air where there are none. */
internal val screenInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.add(WindowInsets(top = 8.dp)).union(WindowInsets(top = 20.dp, bottom = 24.dp))

internal val windowSize: DpSize
    @Composable get() = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.toSize().toDpSize() }

// ---- buttons

@Composable
internal fun RoundButton(icon: DrawableResource, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.tap(CircleShape, onClick = onClick).glass(CircleShape).size(48.dp), Alignment.Center) {
        Glyph(icon, 24.dp, description = description)
    }
}

/** [onClick] is null on a picture of the screen. */
@Composable
internal fun SettingsButton(onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .then(if (onClick != null) Modifier.tap(CircleShape, onClick = onClick) else Modifier)
            .glass(CircleShape)
            .heightIn(min = 48.dp)
            .padding(start = 13.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(Res.drawable.companion_ic_settings, 24.dp)
        Body(stringResource(Res.string.companion_settings), 16, weight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
internal fun WideButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, isMain: Boolean = true, icon: DrawableResource? = null) {
    val ink = if (isMain) Palette.onInk else Palette.ink
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tap(buttonShape, onClick = onClick)
            .then(if (isMain) Modifier.background(Palette.ink, buttonShape) else Modifier.border(1.dp, Palette.outline, buttonShape))
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, 22.dp, color = ink)
        Body(text, 18, color = ink, weight = FontWeight.SemiBold, align = TextAlign.Center)
    }
}

private fun Modifier.glass(shape: Shape): Modifier = background(Color(0xFF14100F).copy(alpha = .62f), shape)
    .border(1.dp, Color(0xFFFFE1BE).copy(alpha = .18f), shape)

// ---- pages

/**
 * @param size of the title, a smaller one is taken when it does not fit
 * @param end something of the page at the right edge of its header
 */
@Composable
internal fun PageHeader(title: String, onBack: () -> Unit, size: Int = 30, end: @Composable () -> Unit = {}) {
    // the largest letters of a button would leave no place for the title
    LimitedFont(HEADER_FONT) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            RoundButton(Res.drawable.companion_ic_back, stringResource(Res.string.companion_back), onBack)
            BoxWithConstraints(Modifier.weight(1f)) {
                Number(title, fittingSize(title, listOf(30, 26, 22, 19, 16).filter { it <= size }, maxWidth), Modifier.semantics { heading() })
            }
            end()
        }
    }
}

private const val HEADER_FONT = 1.4f

/** For words that stand side by side: the font of the phone makes them at most [limit] times larger. */
@Composable
internal fun LimitedFont(limit: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val limited = if (density.fontScale > limit) Density(density.density, limit) else density
    CompositionLocalProvider(LocalDensity provides limited, content = content)
}

/**
 * A page with a header that stays and a content of the width that is good to read.
 * The content goes to the very bottom of the screen and keeps its last lines above [bottom] itself.
 */
@Composable
internal fun Page(header: @Composable () -> Unit, light: Color = warmLight, width: Dp = pageWidth, content: @Composable ColumnScope.(bottom: Dp) -> Unit) {
    val insets = screenInsets
    val bottom = insets.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize().quiet(light).windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = width).fillMaxHeight()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { header() }
            content(bottom)
        }
    }
}

@Composable
internal fun HairLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.hair))

// ---- plates

internal fun Modifier.plate(isGolden: Boolean = false): Modifier {
    val fill = if (isGolden) {
        Brush.verticalGradient(listOf(Color(0xFFF4C75A), Color(0xFFE5AC36)))
    } else {
        Brush.verticalGradient(0f to Color(0xFF3A281E), .58f to Color(0xFF261D19), 1f to Color(0xFF201A18))
    }
    val edge = if (isGolden) {
        Brush.verticalGradient(0f to Color.White.copy(alpha = .45f), .08f to Color.Transparent)
    } else {
        Brush.verticalGradient(0f to Color(0xFFFFCD82).copy(alpha = .46f), .08f to Color(0xFFFFBE78).copy(alpha = .11f))
    }
    return dropShadow(plateShape, Shadow(radius = 30.dp, color = Color.Black.copy(alpha = .35f), offset = DpOffset(0.dp, 18.dp)))
        .background(fill, plateShape)
        .border(1.dp, edge, plateShape)
}

/** A page is behind it, [label] says to a screen reader what a tap does. */
@Composable
internal fun PlateRow(title: String, text: String?, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tap(plateShape, label, onClick)
            .plate()
            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Body(title, 18, weight = FontWeight.Medium)
            if (text != null) Body(text, 16, color = Palette.dim)
        }
        Glyph(Res.drawable.companion_ic_next, 22.dp, color = Palette.dim)
    }
}

/** 8 dp more than the text of the page on both sides. */
internal fun Modifier.wider(): Modifier = layout { measurable, constraints ->
    val more = 16.dp.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + more, maxWidth = constraints.maxWidth + more))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-more / 2, 0) }
}

// ---- items and heroes

/** The picture of an item as the shop has it, null - the recipe. */
@Composable
internal fun ItemPicture(
    item: Item?,
    width: Dp,
    modifier: Modifier = Modifier,
    isOwned: Boolean = false,
    isLater: Boolean = false,
    ring: Color? = null,
    description: String? = null,
) {
    val height = width * 8 / 11
    val radius = if (width > 40.dp) 7.dp else 5.dp
    val shape = RoundedCornerShape(radius)
    Box(modifier.size(width, height).then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .dropShadow(shape, Shadow(radius = 10.dp, color = Color.Black.copy(alpha = .4f), offset = DpOffset(0.dp, 4.dp)))
                .then(if (ring != null) Modifier.ring(ring, radius) else Modifier),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isLater) .6f else 1f)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF3A2F25), Color(0xFF241D18)))),
            contentAlignment = Alignment.Center,
        ) {
            when {
                item == null -> Glyph(Res.drawable.companion_ic_scroll, height * .72f, color = Color(0xFFD9BE93))
                item.key != null -> Picture("items/${item.key}/full.webp", null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Box(Modifier.fillMaxSize().pictureEdge(shape))
        if (isOwned) Tick(Modifier.align(Alignment.BottomEnd).offset(8.5.dp, 8.5.dp))
    }
}

/** The green mark of a part that is bought, with a dark ring to stand off the picture. */
@Composable
private fun Tick(modifier: Modifier) {
    Box(modifier.size(25.dp).background(Color(0xFF231B17), CircleShape).padding(2.5.dp).background(Palette.green, CircleShape), Alignment.Center) {
        Glyph(Res.drawable.companion_ic_check, 14.dp, color = Palette.onGreen, description = stringResource(Res.string.companion_pick_owned))
    }
}

@Composable
internal fun HeroPicture(hero: Hero?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(7.dp)
    Box(modifier.size(72.dp, 44.dp).clip(shape).background(Palette.track)) {
        if (hero != null) Picture(heroPicture(hero), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().pictureEdge(shape))
    }
}

internal fun heroPicture(hero: Hero): String = "heroes/${hero.key}/full.webp"

internal fun Modifier.pictureEdge(shape: Shape): Modifier = border(
    width = 1.dp,
    brush = Brush.verticalGradient(0f to Color(0xFFFFEBD0).copy(alpha = .45f), .2f to Color(0xFFFFE2B4).copy(alpha = .22f)),
    shape = shape,
)

private fun Modifier.ring(color: Color, radius: Dp): Modifier = drawBehind {
    val out = 1.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-out, -out),
        size = Size(size.width + 2 * out, size.height + 2 * out),
        cornerRadius = CornerRadius(radius.toPx() + out),
        style = Stroke(2.dp.toPx()),
    )
}

// ---- progress

internal enum class SegmentLook { QUIET, HOT, ON_GOLD }

/** A piece of the progress line, [share] 0..1; the hot one is the one the gold goes to now. */
@Composable
internal fun Segment(share: Float, look: SegmentLook, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).drawBehind { drawSegment(share.coerceIn(0f, 1f), look) })
}

private fun DrawScope.drawSegment(share: Float, look: SegmentLook) {
    val radius = CornerRadius(size.height / 2)
    val end = size.width * share
    drawRoundRect(if (look == SegmentLook.ON_GOLD) Palette.dark.copy(alpha = .25f) else Palette.track, cornerRadius = radius)
    if (end <= 0f) return
    val fill = when (look) {
        SegmentLook.QUIET -> Brush.horizontalGradient(listOf(Color(0xFF9A6A2C), Color(0xFFD9A243)), endX = end)
        SegmentLook.HOT -> Brush.horizontalGradient(0f to Color(0xFFC4562B), .7f to Color(0xFFF2A23E), 1f to Color(0xFFFFE2A0), endX = end)
        SegmentLook.ON_GOLD -> Brush.horizontalGradient(listOf(Palette.dark, Palette.dark), endX = end)
    }
    drawRoundRect(fill, size = Size(end, size.height), cornerRadius = radius)
    if (look == SegmentLook.HOT && share < 1f) {
        val spot = Offset(end, size.height / 2)
        val glow = Brush.radialGradient(
            0f to Color(0xFFFFD68C).copy(alpha = .75f),
            .38f to Color(0xFFFFA046).copy(alpha = .22f),
            .68f to Color.Transparent,
            center = spot,
            radius = 18.dp.toPx(),
        )
        drawCircle(glow, 13.dp.toPx(), spot)
    }
}
