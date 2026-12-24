package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** The edges of a list that slides from under the menu: the room for the bars of the phone grows with [openPart], 1 is the whole screen. */
@Composable
fun rememberMenuPadding(openPart: () -> Float): PaddingValues {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return remember(top, bottom, openPart) { MenuPadding(top, bottom, openPart) }
}

/** [openPart] is read while the list is laid out: a moving menu builds nothing anew. */
@Stable
private class MenuPadding(private val top: Dp, private val bottom: Dp, private val openPart: () -> Float) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = 4.dp
    override fun calculateTopPadding() = 6.dp + top * openPart()
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = 4.dp
    override fun calculateBottomPadding() = 6.dp + bottom * openPart()
}
