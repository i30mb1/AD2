package n7.ad2.companion.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import n7.ad2.companion.engine.MatchReplay

/**
 * Where the map of a match stands.
 *
 * @property from the first second on the clock worth a look: nothing happens long before the horn
 */
@Stable
internal class Playback(val from: Int, val until: Int, at: Float? = null) {

    /** Seconds on the clock, null - the whole match is on the map at once. */
    var at by mutableStateOf(at)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    private var speed = FAST
    private var stopAt = until

    fun toggle() {
        isPlaying = !isPlaying
        if (!isPlaying) return
        speed = FAST
        stopAt = until
        if (at == null) at = from.toFloat()
    }

    /** By hand; a match that was going goes on from there. */
    fun seek(clock: Float) {
        at = clock.coerceIn(from.toFloat(), until.toFloat())
        speed = FAST
        stopAt = until
    }

    /** The last seconds before [clock], slowly enough to see who came from where. */
    fun show(clock: Int) {
        at = (clock - BEFORE).coerceIn(from, until).toFloat()
        speed = SLOW
        stopAt = minOf(clock + AFTER, until)
        isPlaying = true
    }

    /** @param seconds of the real time */
    fun advance(seconds: Float) {
        val now = (at ?: return) + seconds * speed
        if (now < stopAt) {
            at = now
            return
        }
        isPlaying = false
        // at the very end everything is shown together again
        at = if (stopAt == until) null else stopAt.toFloat()
    }

    companion object {
        private const val BEFORE_HORN = -15

        /** Seconds of the match in a second: an hour takes three minutes. */
        private const val FAST = 20f
        private const val SLOW = 4f
        private const val BEFORE = 20
        private const val AFTER = 2

        fun of(replay: MatchReplay) = Playback(maxOf(replay.from, BEFORE_HORN).coerceAtMost(replay.until), replay.until)

        fun saver(replay: MatchReplay) = Saver<Playback, Float>(save = { it.at }, restore = { at -> of(replay).also { it.seek(at) } })
    }
}

@Composable
internal fun rememberPlayback(replay: MatchReplay): Playback {
    val playback = rememberSaveable(replay, saver = Playback.saver(replay)) { Playback.of(replay) }
    LaunchedEffect(playback, playback.isPlaying) {
        var last = withFrameNanos { it }
        while (playback.isPlaying) withFrameNanos { now ->
            playback.advance((now - last) / 1e9f)
            last = now
        }
    }
    return playback
}
