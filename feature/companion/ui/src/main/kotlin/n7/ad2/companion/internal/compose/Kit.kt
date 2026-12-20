package n7.ad2.companion.internal.compose

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import kotlin.math.abs
import n7.ad2.companion.engine.Item
import n7.ad2.feature.companion.ui.R

/** The screens are dark whatever the theme of the app: the phone lies next to a monitor. */
internal object Palette {
    val ink = Color(0xFFF7EFE4)
    val dim = Color(0xFFC3B6A8)
    val gold = Color(0xFFF2C14E)
    val green = Color(0xFF6FE0A6)
    val onGreen = Color(0xFF0E2419)
    val red = Color(0xFFF44336)
    val blue = Color(0xFF9CCBF2)
    val pink = Color(0xFFFFB0A3)
    val cold = Color(0xFFD5DCE6)
    val base = Color(0xFF141213)

    /** The ink of the golden plate. */
    val dark = Color(0xFF2A1C08)
    val darkDim = Color(0xFF4A330C)
    val onInk = Color(0xFF1C1512)
    val hair = Color(0xFFFFDCB4).copy(alpha = .13f)
    val outline = Color(0xFFFFE1BE).copy(alpha = .28f)
    val track = Color(0xFFFFE2BE).copy(alpha = .15f)
}

private val displayFont = FontFamily(Font(R.font.alegreya_sans_bold, FontWeight.Bold))

/** The packets are late: the numbers are shown dim. */
internal val LocalFaded = staticCompositionLocalOf { false }

private val centered = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * Style of the big numbers and names. They are made to be read from a distance, so the size is in dp:
 * a large system font would only push them off the plate.
 */
@Composable
internal fun numberStyle(size: Int, color: Color = Palette.ink, lineHeight: Int = size, letterSpacing: TextUnit = TIGHT): TextStyle =
    with(LocalDensity.current) {
        TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = size.dp.toSp(),
            lineHeight = lineHeight.dp.toSp(),
            lineHeightStyle = centered,
            letterSpacing = letterSpacing,
            fontFeatureSettings = "lnum, tnum",
            color = if (LocalFaded.current) color.copy(alpha = color.alpha * FADED) else color,
        )
    }

@Composable
internal fun Number(text: String, size: Int, modifier: Modifier = Modifier, color: Color = Palette.ink, lineHeight: Int = size) =
    Number(AnnotatedString(text), size, modifier, color, lineHeight)

@Composable
internal fun Number(
    text: AnnotatedString,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = Palette.ink,
    lineHeight: Int = size,
    letterSpacing: TextUnit = TIGHT,
) {
    BasicText(text, modifier, numberStyle(size, color, lineHeight, letterSpacing), maxLines = 1, softWrap = false)
}

@Composable
internal fun Heading(text: String, size: Int, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    BasicText(
        text = text,
        modifier = modifier.semantics { heading() },
        style = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = size.sp,
            lineHeight = (size * 1.12f).sp,
            lineHeightStyle = centered,
            letterSpacing = TIGHT,
            fontFeatureSettings = "lnum",
            lineBreak = LineBreak.Heading,
            textAlign = align,
            color = Palette.ink,
        ),
    )
}

@Composable
internal fun Body(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = Palette.ink,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) = Body(AnnotatedString(text), size, modifier, color, weight, align, maxLines)

@Composable
internal fun Body(
    text: AnnotatedString,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = Palette.ink,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontSize = size.sp,
            lineHeight = (size * 1.34f).sp,
            lineHeightStyle = centered,
            fontWeight = weight,
            lineBreak = if (align == TextAlign.Center) LineBreak.Heading else LineBreak.Paragraph,
            textAlign = align,
            color = color,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The first of [sizes] with which [text] takes one line of [width], the last one when none does. */
@Composable
internal fun fittingSize(text: String, sizes: List<Int>, width: Dp): Int {
    val measurer = rememberTextMeasurer()
    val style = numberStyle(sizes.first())
    val density = LocalDensity.current
    return remember(text, sizes, width, style, density) {
        val full = measurer.measure(text, style, softWrap = false).size.width
        val available = with(density) { width.toPx() }
        sizes.firstOrNull { full * it / sizes.first() <= available } ?: sizes.last()
    }
}

@Composable
internal fun numberWidth(text: String, size: Int): Dp = width(text, numberStyle(size))

/** Of the widest text of the page, a name. */
@Composable
internal fun bodyWidth(text: String, size: Int): Dp = width(text, TextStyle(fontSize = size.sp, fontWeight = FontWeight.SemiBold))

@Composable
private fun width(text: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, density) { with(density) { measurer.measure(text, style, softWrap = false).size.width.toDp() } }
}

/** [description] only where no text is next to the icon. */
@Composable
internal fun Glyph(@DrawableRes icon: Int, size: Dp, modifier: Modifier = Modifier, color: Color = Palette.ink, description: String? = null) {
    Image(painterResource(icon), description, modifier.size(size), colorFilter = ColorFilter.tint(color))
}

/** A button of any look: it gives way under the finger and is outlined under the keyboard. */
@Composable
internal fun Modifier.tap(shape: Shape, label: String? = null, onClick: () -> Unit): Modifier {
    val interactions = remember { MutableInteractionSource() }
    return pressFeedback(shape, interactions)
        .clickable(interactions, indication = null, onClickLabel = label, role = Role.Button, onClick = onClick)
}

@Composable
internal fun Modifier.pressFeedback(shape: Shape, interactions: MutableInteractionSource): Modifier {
    val isPressed by interactions.collectIsPressedAsState()
    val isFocused by interactions.collectIsFocusedAsState()
    val isHovered by interactions.collectIsHoveredAsState()
    val scale by animateFloatAsState(if (isPressed) PRESSED_SCALE else 1f, tween(PRESS_MILLIS, easing = EaseOut), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        if (isHovered) drawOutline(outline, Color.White, alpha = .06f)
        if (isFocused) {
            drawOutline(outline, Palette.base, style = Stroke(6.dp.toPx()))
            drawOutline(outline, Palette.ink, style = Stroke(3.dp.toPx()))
        }
    }
}

/** "18:40", "−0:45": the seconds are of one width, the minutes are not, so there is no hole after a one. */
internal fun clockText(seconds: Int): AnnotatedString = buildAnnotatedString {
    if (seconds < 0) append('\u2212')
    withStyle(SpanStyle(fontFeatureSettings = "lnum, pnum")) { append("${abs(seconds) / 60}") }
    append(":%02d".format(abs(seconds) % 60))
}

@Composable
internal fun goldText(gold: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(gold, locale) { NumberFormat.getIntegerInstance(locale).format(gold) }
}

/** null is the recipe. */
@Composable
internal fun itemName(item: Item?): String = item?.name ?: stringResource(R.string.companion_recipe)

private val TIGHT = (-.01).em
private const val FADED = .45f
private const val PRESSED_SCALE = .97f
private const val PRESS_MILLIS = 160
