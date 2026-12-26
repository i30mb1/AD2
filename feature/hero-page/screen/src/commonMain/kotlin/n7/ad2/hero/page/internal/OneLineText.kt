package n7.ad2.hero.page.internal

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import n7.ad2.core.ui.compose.view.FittingLetters

/**
 * Words that have only one line. A large system font on a narrow phone: smaller letters are better than a half of the words.
 *
 * @param smallest letters, in dp: the place is as narrow with a large font of the phone
 */
@Composable
internal fun OneLineText(text: String, style: TextStyle, smallest: Dp, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        autoSize = FittingLetters(smallest = with(LocalDensity.current) { smallest.toSp() }, largest = style.fontSize),
    )
}

/** For a place that does not grow: the font of the phone makes the words in it at most [limit] times larger. */
@Composable
internal fun LimitedFont(limit: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val limited = if (density.fontScale > limit) Density(density.density, limit) else density
    CompositionLocalProvider(LocalDensity provides limited, content = content)
}
