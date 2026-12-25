package n7.ad2.sections.internal

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The size of the screen that lies beside the menu, the same as on Android. */
private const val SMALL = 0.6f
private val shift = 130.dp
private val shadow = 10.dp

/** Per second: a faster flick opens and closes wherever the finger has stopped. */
private val flick = 400.dp

@Stable
internal class SlidingMenuState {

    /** How much of the screen is out from under the menu: 0 - it lies small beside the cards, 1 - it is the whole window. */
    var openPart by mutableFloatStateOf(0f)
        private set

    val isMenuSeen by derivedStateOf { openPart < 1f }

    private var settling: Job? = null

    fun openAtOnce() {
        settling?.cancel()
        openPart = 1f
    }

    internal fun onTouched() {
        settling?.cancel()
    }

    internal fun drag(part: Float) {
        openPart = (openPart + part).coerceIn(0f, 1f)
    }

    internal fun onReleased(settling: Job) {
        this.settling = settling
    }

    internal suspend fun settle(target: Float) =
        animate(openPart, target, animationSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f)) { value, _ -> openPart = value.coerceIn(0f, 1f) }
}

/**
 * The menu of Android made for the iPhone: the [screen] lies small over the [menu] on the right, a finger pulls it over the whole window and back.
 *
 * @param menuWidth from the left edge of the window, the small screen never covers it
 */
@Composable
internal fun SlidingMenu(state: SlidingMenuState, menuWidth: Dp, menu: @Composable () -> Unit, screen: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val offset = with(density) { (menuWidth - maxWidth * ((1 - SMALL) / 2)).coerceAtLeast(shift).toPx() }
    val fast = with(density) { flick.toPx() }
    Box(
        Modifier.fillMaxSize().draggable(
            state = rememberDraggableState { moved -> state.drag(-moved / offset) },
            orientation = Orientation.Horizontal,
            onDragStarted = { state.onTouched() },
            onDragStopped = { velocity ->
                val isOpened = if (velocity < -fast) true else if (velocity > fast) false else state.openPart > 0.5f
                state.onReleased(launch { state.settle(if (isOpened) 1f else 0f) })
            },
        ),
    ) {
        // what is covered is not drawn and not read aloud
        val covered = remember { Modifier.clearAndSetSemantics { } }
        Box(Modifier.fillMaxSize().drawWithContent { if (state.isMenuSeen) drawContent() }.then(if (state.isMenuSeen) Modifier else covered)) { menu() }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val closedPart = 1 - state.openPart
                    translationX = offset * closedPart
                    scaleX = 1 - closedPart * (1 - SMALL)
                    scaleY = scaleX
                    shadowElevation = if (state.isMenuSeen) shadow.toPx() else 0f
                    clip = true
                }
                // a touch of an empty place does not reach the cards under it
                .pointerInput(Unit) { },
        ) { screen() }
    }
}
