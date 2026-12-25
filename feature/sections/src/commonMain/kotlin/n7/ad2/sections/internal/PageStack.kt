package n7.ad2.sections.internal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState.InProgress
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private const val SLIDE_MS = 350

/** The last of [pages] is on the screen. As everywhere on the iPhone, a page comes from the right and goes after the finger from the left edge. */
@Composable
internal fun PageStack(pages: List<Page>, onBack: () -> Unit, modifier: Modifier = Modifier, content: @Composable (Page) -> Unit) {
    val top = pages.last()
    val under = pages.getOrNull(pages.lastIndex - 1)
    val shown = remember { SeekableTransitionState(top) }
    val transition = rememberTransition(shown)

    val back = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(back, isBackEnabled = under != null, onBackCompleted = onBack)
    val isDragged = under != null && back.transitionState is InProgress

    LaunchedEffect(top, isDragged) {
        when {
            isDragged -> snapshotFlow { (back.transitionState as? InProgress)?.latestEvent?.progress }.filterNotNull().collect { shown.seekTo(it, checkNotNull(under)) }
            shown.currentState != top -> shown.animateTo(top)
            // the finger has changed its mind
            shown.targetState != top -> {
                coroutineScope { animate(shown.fraction, 0f, animationSpec = tween((shown.fraction * SLIDE_MS).toInt())) { fraction, _ -> launch { shown.seekTo(fraction) } } }
                shown.snapTo(top)
            }
        }
    }
    transition.AnimatedContent(
        modifier = modifier,
        transitionSpec = { slide(isOpened = pages.indexOf(initialState) in 0..<pages.indexOf(targetState), depth = pages.indexOf(targetState), if (isDragged) LinearEasing else FastOutSlowInEasing) },
    ) { page -> content(page) }
}

private fun slide(isOpened: Boolean, depth: Int, easing: Easing): ContentTransform {
    val spec = tween<IntOffset>(SLIDE_MS, easing = easing)
    return ContentTransform(
        targetContentEnter = slideInHorizontally(spec) { width -> if (isOpened) width else -width / 3 },
        initialContentExit = slideOutHorizontally(spec) { width -> if (isOpened) -width / 3 else width },
        targetContentZIndex = depth.toFloat(),
        sizeTransform = null,
    )
}
