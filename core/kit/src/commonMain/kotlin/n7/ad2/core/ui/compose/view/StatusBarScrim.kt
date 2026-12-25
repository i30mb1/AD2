package n7.ad2.core.ui.compose.view

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import n7.ad2.core.ui.compose.AppTheme

/**
 * Keeps the clock readable: what is scrolled under the bar of the phone is not seen there.
 *
 * @param isShown false while the top of the screen is where it began
 * @param openPart how much of the screen is open from under the menu, 1 is all of it. It is read while the screen is laid out: a moving menu builds nothing anew
 */
@Composable
fun StatusBarScrim(isShown: () -> Boolean, openPart: () -> Float = { 1f }) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val color = AppTheme.color.background
    val isSeen by remember(isShown) { derivedStateOf(isShown) }
    val alpha = animateFloatAsState(if (isSeen) 1f else 0f)
    Spacer(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val height = (top * openPart()).roundToPx()
                val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                layout(placeable.width, height) { placeable.place(0, 0) }
            }
            .drawBehind { drawRect(color, alpha = alpha.value) },
    )
}
