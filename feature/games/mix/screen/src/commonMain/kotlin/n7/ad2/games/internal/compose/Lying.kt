package n7.ad2.games.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The window is wider than it is high: a phone or an iPad on its side. The parts of a game stand beside each other there. */
internal val isLying: Boolean
    @Composable get() = LocalWindowInfo.current.containerSize.run { width > height }

/** The width of the window in dp */
internal val windowWidth: Dp
    @Composable get() = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

/** A small phone that stands, with the text made large: the pictures give their place to the words */
internal val isTight: Boolean
    @Composable get() = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.run { height > width && height.toDp() < 500.dp * fontScale } }

/** An iPad or a tablet, however it is held: the sizes made for a phone leave half of it empty */
internal val isLarge: Boolean
    @Composable get() = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.run { minOf(width, height).toDp() } } >= 600.dp
