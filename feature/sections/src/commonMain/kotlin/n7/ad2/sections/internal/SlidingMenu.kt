package n7.ad2.sections.internal

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import n7.ad2.drawer.menu.MenuGrip
import n7.ad2.drawer.menu.OpenArrow

/** The size of the screen that lies beside the menu, the same as on Android. */
private const val SMALL = 0.6f
private val shift = 130.dp
private val shadow = 10.dp
private val arrowInset = 8.dp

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

    /** Finishes what the finger has begun, or does it without one. */
    fun slide(scope: CoroutineScope, isOpened: Boolean) {
        settling?.cancel()
        settling = scope.launch { settle(if (isOpened) 1f else 0f) }
    }

    private suspend fun settle(target: Float) =
        animate(openPart, target, animationSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f)) { value, _ -> openPart = value.coerceIn(0f, 1f) }
}

/**
 * The menu of Android made for the iPhone: the [screen] lies small over the [menu] on the right, a finger pulls it over the whole window and back.
 * The small one is only looked at and scrolled: a tap anywhere on it opens it.
 *
 * @param menuWidth from the left edge of the window, the small screen never covers it
 */
@Composable
internal fun SlidingMenu(state: SlidingMenuState, menuWidth: Dp, menu: @Composable () -> Unit, screen: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offset = with(density) { (menuWidth - maxWidth * ((1 - SMALL) / 2)).coerceAtLeast(shift).toPx() }
    val fast = with(density) { flick.toPx() }
    val width = constraints.maxWidth
    fun smallTop(height: Int) = height * (1 - state.openPart) * (1 - SMALL) / 2
    fun smallLeft(width: Int) = offset * (1 - state.openPart) + width * (1 - state.openPart) * (1 - SMALL) / 2
    // the keyboard would stay over the cards
    val focus = LocalFocusManager.current
    LaunchedEffect(state.isMenuSeen) { if (state.isMenuSeen) focus.clearFocus() }
    Box(
        Modifier.fillMaxSize().draggable(
            state = rememberDraggableState { moved -> state.drag(-moved / offset) },
            orientation = Orientation.Horizontal,
            onDragStarted = { state.onTouched() },
            onDragStopped = { velocity ->
                val isOpened = if (velocity < -fast) true else if (velocity > fast) false else state.openPart > 0.5f
                state.slide(scope, isOpened)
            },
        ).pointerInput(state, offset) {
            // here and not on the small screen itself: that one moves under the finger and measures it with its own small steps
            onTapOfSmall(isOnSmall = { state.isMenuSeen && it.x > smallLeft(size.width) && it.y in smallTop(size.height)..size.height - smallTop(size.height) }) { state.slide(scope, isOpened = true) }
        },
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
                },
        ) { screen() }
        if (state.isMenuSeen) {
            OpenArrow(
                onClick = { state.slide(scope, isOpened = true) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        // on the edge of the small screen, goes with it and fades away
                        translationX = smallLeft(width) + arrowInset.toPx()
                        alpha = 1 - state.openPart
                    },
            )
        } else {
            MenuGrip(onClick = { state.slide(scope, isOpened = false) }, modifier = Modifier.align(Alignment.CenterStart).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)))
        }
    }
}

/**
 * The touches are seen before the screen sees them. Nothing on it can be pressed: every finger is taken from it at once, only a scroll and a pull
 * do not mind that. An empty place does not let them through to the cards.
 */
private suspend fun PointerInputScope.onTapOfSmall(isOnSmall: (Offset) -> Boolean, onTap: () -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!isOnSmall(down.position)) return@awaitEachGesture
    down.consume()
    var isTap = true
    do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { change ->
            if (change.changedToDown() || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) isTap = false
            if (change.changedToDown() || change.changedToUp() && isTap) change.consume()
        }
    } while (event.changes.any { it.pressed })
    if (isTap) onTap()
}
