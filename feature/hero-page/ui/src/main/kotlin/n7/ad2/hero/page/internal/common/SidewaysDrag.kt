package n7.ad2.hero.page.internal.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView

/**
 * The tab pager sits outside the tab fragment and takes every sideways drag for a tab switch. A touch that starts
 * on a horizontally scrolling row keeps the drag inside the fragment, so the row scrolls and the tab stays.
 */
@Composable
internal fun Modifier.keepsSidewaysDrag(): Modifier {
    val view = LocalView.current
    return pointerInput(view) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            view.parent?.requestDisallowInterceptTouchEvent(true)
        }
    }
}
