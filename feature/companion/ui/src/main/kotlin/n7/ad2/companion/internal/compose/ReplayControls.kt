package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import n7.ad2.companion.engine.BuildingKind
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.MatchReplay
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.ReplayBuilding
import n7.ad2.feature.companion.ui.R

/** Something worth a line under the map. */
internal sealed interface ReplayEvent {
    val at: Int

    data class Death(override val at: Int) : ReplayEvent
    data class Kill(override val at: Int) : ReplayEvent
    data class Fall(override val at: Int, val building: ReplayBuilding) : ReplayEvent
    data class Purchase(override val at: Int, val valve: String) : ReplayEvent
}

/** In the order of time; of two at the same second the more important one is the later. */
internal fun events(replay: MatchReplay, story: MatchStory): List<ReplayEvent> = buildList {
    story.purchases.forEach { purchase -> purchase.at?.let { add(ReplayEvent.Purchase(it, purchase.valve)) } }
    replay.buildings.forEach { building -> if (building.isFallSeen) building.fellAt?.let { add(ReplayEvent.Fall(it, building)) } }
    replay.kills.forEach { add(ReplayEvent.Kill(it)) }
    story.deaths.forEach { add(ReplayEvent.Death(it.at)) }
}.sortedBy(ReplayEvent::at)

/** What has just happened, null when it was a while ago. */
internal fun List<ReplayEvent>.last(clock: Int): ReplayEvent? = lastOrNull { it.at <= clock }?.takeIf { clock - it.at <= FRESH }

/** The button, the line of time with the deaths on it and the words about the moment. */
@Composable
internal fun ReplayControls(playback: Playback, replay: MatchReplay, story: MatchStory, catalog: Catalog, modifier: Modifier = Modifier) {
    val events = remember(replay, story) { events(replay, story) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            RoundButton(
                icon = if (playback.isPlaying) R.drawable.companion_ic_pause else R.drawable.companion_ic_play,
                description = stringResource(if (playback.isPlaying) R.string.companion_replay_pause else R.string.companion_replay_play),
                onClick = playback::toggle,
            )
            TimeLine(playback, events, Modifier.weight(1f))
        }
        val clock by remember(playback) { derivedStateOf { playback.at?.let { floor(it).toInt() } } }
        Row(Modifier.fillMaxWidth().heightIn(min = wordsHeight), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            val now = clock
            if (now == null) {
                Body(stringResource(R.string.companion_replay_hint), 16, color = Palette.dim, maxLines = 2)
            } else {
                Number(clockText(now), 24, Modifier.widthIn(min = 62.dp))
                val isSeen = replay.place(replay.heroes.first(), now.toFloat()) != null
                val (text, color) = events.last(now)?.words(catalog) ?: if (isSeen) return@Row else stringResource(R.string.companion_replay_unseen) to Palette.dim
                Body(text, 17, Modifier.weight(1f), color, FontWeight.Medium, maxLines = 2)
            }
        }
    }
}

@Composable
private fun ReplayEvent.words(catalog: Catalog): Pair<String, Color> = when (this) {
    is ReplayEvent.Death -> stringResource(R.string.companion_replay_death) to Palette.pink
    is ReplayEvent.Kill -> stringResource(R.string.companion_replay_kill) to Palette.green
    is ReplayEvent.Purchase -> stringResource(R.string.companion_replay_bought, catalog.item(valve)?.name.orEmpty()) to Palette.gold
    is ReplayEvent.Fall -> {
        val (own, enemy) = when (building.kind) {
            BuildingKind.TOWER -> R.string.companion_replay_tower_own to R.string.companion_replay_tower_enemy
            BuildingKind.BARRACKS -> R.string.companion_replay_barracks_own to R.string.companion_replay_barracks_enemy
            BuildingKind.ANCIENT -> R.string.companion_replay_ancient_own to R.string.companion_replay_ancient_enemy
        }
        if (building.isOwn) stringResource(own) to Palette.pink else stringResource(enemy) to Palette.green
    }
}

/** Goes under a finger, with the arrows and by the words of TalkBack; red are the deaths, green the kills. */
@Composable
private fun TimeLine(playback: Playback, events: List<ReplayEvent>, modifier: Modifier) {
    val from = playback.from.toFloat()
    val length = maxOf(1f, playback.until - from)
    val width = remember { mutableFloatStateOf(1f) }
    val interactions = remember { MutableInteractionSource() }
    val isFocused by interactions.collectIsFocusedAsState()
    val name = stringResource(R.string.companion_replay_position)
    val current by rememberUpdatedState(playback)
    fun seekTo(x: Float) = current.seek(current.from + (x / width.floatValue).coerceIn(0f, 1f) * maxOf(1, current.until - current.from))
    val dragged = remember { mutableFloatStateOf(0f) }
    val clock = playback.at?.toInt()
    Canvas(
        modifier
            .height(48.dp)
            .systemGestureExclusion()
            .onSizeChanged { width.floatValue = maxOf(1f, it.width.toFloat()) }
            .semantics {
                contentDescription = name
                if (clock != null) stateDescription = clockText(clock).text
                progressBarRangeInfo = ProgressBarRangeInfo(clock?.toFloat() ?: from, from..from + length)
                setProgress { playback.seek(it); true }
            }
            .onKeyEvent { event ->
                val step = when (event.key) {
                    Key.DirectionLeft -> -KEY_STEP
                    Key.DirectionRight -> KEY_STEP
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) playback.seek((playback.at ?: from) + step)
                true
            }
            .focusable(interactionSource = interactions)
            .pointerInput(Unit) { detectTapGestures { seekTo(it.x) } }
            .draggable(
                state = rememberDraggableState { dragged.floatValue += it; seekTo(dragged.floatValue) },
                orientation = Orientation.Horizontal,
                onDragStarted = { current.hold(); dragged.floatValue = it.x; seekTo(it.x) },
                onDragStopped = { current.release() },
            ),
    ) {
        fun x(clock: Float) = (clock - from) / length * size.width
        val middle = size.height / 2
        val line = 4.dp.toPx()
        drawLine(Palette.track, Offset(0f, middle), Offset(size.width, middle), line, StrokeCap.Round)
        val at = playback.at
        if (at != null) drawLine(Palette.gold, Offset(0f, middle), Offset(x(at), middle), line, StrokeCap.Round)
        events.forEach { event ->
            val color = when (event) {
                is ReplayEvent.Death -> Palette.red
                is ReplayEvent.Kill -> Palette.green
                else -> return@forEach
            }
            val half = (if (event is ReplayEvent.Death) 9.dp else 6.dp).toPx()
            drawLine(color, Offset(x(event.at.toFloat()), middle - half), Offset(x(event.at.toFloat()), middle + half), 3.dp.toPx(), StrokeCap.Round)
        }
        val thumb = Offset(x(at ?: from), middle)
        if (isFocused) drawCircle(Palette.ink.copy(alpha = .3f), 15.dp.toPx(), thumb)
        drawCircle(Palette.base, 11.dp.toPx(), thumb)
        drawCircle(Palette.ink, 9.dp.toPx(), thumb)
    }
}

/** Room for two lines all the time: what is under them must not jump while the match is played. */
private val wordsHeight: Dp @Composable get() = with(LocalDensity.current) { 17.sp.toDp() } * 1.34f * 2 + 2.dp

/** The line of time with the words under it. */
internal val controlsHeight: Dp @Composable get() = 48.dp + wordsHeight

/** Seconds of the match a line about something stays. */
private const val FRESH = 40

/** Seconds. */
private const val KEY_STEP = 10f
