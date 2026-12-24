package n7.ad2.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember

/** How much of the screen is open from under the menu. Without the menu (in a demo app) all of it is, right away. */
@Composable
fun rememberDrawerPercent(source: DrawerPercentListener?): State<Float> {
    val percent = remember { mutableFloatStateOf(if (source == null) 1f else 0f) }
    DisposableEffect(source) {
        val listener: (Float) -> Unit = { percent.floatValue = it }
        source?.setDrawerPercentListener(listener)
        onDispose { source?.removeDrawerPercentListener(listener) }
    }
    return percent
}
