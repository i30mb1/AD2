package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** The last tile is scrolled out from under the round button "to the top". */
private val UNDER_BUTTON = 68.dp

/** The edges of a list that slides from under the menu: the room for the bars of the phone grows with [openPart], 1 is the whole screen. */
@Composable
fun rememberMenuPadding(openPart: () -> Float, side: Dp = 4.dp): PaddingValues {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return remember(top, bottom, side, openPart) { MenuPadding(top, bottom, side, openPart) }
}

/** [openPart] is read while the list is laid out: a moving menu builds nothing anew. */
@Stable
private class MenuPadding(private val top: Dp, private val bottom: Dp, private val side: Dp, private val openPart: () -> Float) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = side
    override fun calculateTopPadding() = 6.dp + top * openPart()
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = side
    override fun calculateBottomPadding() = UNDER_BUTTON + bottom * openPart()
}

/** A row that is scrolled sideways begins and ends at the edges of the screen, not at the [side] the list around it keeps. */
fun Modifier.toScreenEdges(side: Dp) = layout { measurable, constraints ->
    val margin = side.roundToPx()
    val width = constraints.maxWidth + margin * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-margin, 0) }
}
