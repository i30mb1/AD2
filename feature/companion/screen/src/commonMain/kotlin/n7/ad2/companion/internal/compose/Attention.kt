package n7.ad2.companion.internal.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import n7.ad2.companion.engine.RuneSpot
import n7.ad2.companion.engine.Signal
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.stringResource

/** Counts everything the player does with the screen. */
internal class Touches {
    var count by mutableIntStateOf(0)
        private set

    /** Something goes on by itself on the screen and somebody looks at it without a touch. */
    var isWatching by mutableStateOf(false)

    fun add() {
        count++
    }
}

internal fun Modifier.countTouches(touches: Touches): Modifier = pointerInput(touches) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
            touches.add()
        }
    }
}.onPreviewKeyEvent {
    touches.add()
    false
}

/** True when nobody touched the screen and nothing was watched for [limit] milliseconds. */
@Composable
internal fun rememberIsIdle(touches: Touches, limit: Long): Boolean {
    var isIdle by remember { mutableStateOf(false) }
    LaunchedEffect(touches, limit) {
        snapshotFlow { touches.count to touches.isWatching }.collectLatest { (_, isWatching) ->
            isIdle = false
            if (isWatching) awaitCancellation()
            delay(limit)
            isIdle = true
        }
    }
    return isIdle
}

/** Moves what stands still for a whole match by a few pixels once a minute, so that it does not burn into the screen. */
@Composable
internal fun rememberShift(): DpOffset {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SHIFT_EVERY)
            step = (step + 1) % shifts.size
        }
    }
    return shifts[step]
}

private val shifts = listOf(DpOffset.Zero, DpOffset(1.dp, 1.dp), DpOffset(0.dp, (-1).dp), DpOffset((-1).dp, 1.dp))

/**
 * Shakes the phone once for every new signal, TalkBack says it. A signal that comes while the app is not in front is let go.
 *
 * @param voice null when the player has not asked to say the signals aloud
 */
@Composable
internal fun SignalAttention(signal: Signal?, voice: Voice?) {
    val shake = rememberShake()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val words = when (signal) {
        is Signal.Rune -> runeWords(signal.spot).replace('\n', ' ')
        is Signal.NoTeleport -> stringResource(Res.string.companion_no_teleport)
        null -> ""
    }
    var lastId by rememberSaveable { mutableIntStateOf(Int.MIN_VALUE) }
    if (voice != null) {
        LifecycleStartEffect(voice) {
            voice.start()
            onStopOrDispose { voice.stop() }
        }
    }
    LaunchedEffect(signal?.id) {
        if (signal == null || signal.id == lastId) return@LaunchedEffect
        lastId = signal.id
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
        shake(signal)
        if (voice != null && !voice.isScreenReaderOn) voice.say(words)
    }
    Box(
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Assertive
            contentDescription = words
        },
    )
}

@Composable
internal fun runeWords(spot: RuneSpot): String = stringResource(
    when (spot) {
        RuneSpot.TOP -> Res.string.companion_check_top
        RuneSpot.BOTTOM -> Res.string.companion_check_bottom
    },
)

/** Nothing came and nobody touched the phone for this long: it may go to sleep. */
internal const val SLEEP_AFTER = 5 * 60_000L
private const val SHIFT_EVERY = 60_000L
