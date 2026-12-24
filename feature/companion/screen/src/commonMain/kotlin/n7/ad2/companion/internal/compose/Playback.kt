package n7.ad2.companion.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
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
internal class Playback private constructor(val from: Int, val until: Int) {

    /** Seconds on the clock, null - the whole match is on the map at once. */
    var at by mutableStateOf<Float?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    private var speed = FAST

    /** The moment that was asked for, null - until the end. */
    private var stopAt: Int? = null
    private var isHeld = false

    fun toggle() {
        isPlaying = !isPlaying
        if (!isPlaying) return
        speed = FAST
        stopAt = null
        if (isAtEnd) at = from.toFloat()
    }

    /** By hand; a match that was going goes on from there. */
    fun seek(clock: Float) {
        at = clock.coerceIn(from.toFloat(), until.toFloat())
        speed = FAST
        stopAt = null
        if (!isHeld) stopAtEnd()
    }

    /** The finger is on the line: the match waits for it. */
    fun hold() {
        isHeld = true
    }

    fun release() {
        isHeld = false
        stopAtEnd()
    }

    /** The one who went to the end by hand wants to see it, not the whole match again. */
    private fun stopAtEnd() {
        if (isAtEnd) isPlaying = false
    }

    private val isAtEnd get() = at.let { it == null || it >= until }

    /** The last seconds before [clock], slowly enough to see who came from where. */
    fun show(clock: Int) {
        at = (clock - BEFORE).coerceIn(from, until).toFloat()
        speed = SLOW
        stopAt = minOf(clock + AFTER, until)
        isPlaying = true
    }

    /** @param seconds of the real time */
    fun advance(seconds: Float) {
        if (isHeld || !isPlaying) return
        // the first frame after the app was away is as long as the whole absence
        val now = (at ?: return) + minOf(seconds, LONGEST_FRAME) * speed
        if (now < (stopAt ?: until)) {
            at = now
            return
        }
        isPlaying = false
        // at the very end everything is shown together again
        at = stopAt?.toFloat()
    }

    companion object {
        private const val BEFORE_HORN = -15

        /** Seconds of the match in a second: an hour takes three minutes. */
        private const val FAST = 20f
        private const val SLOW = 4f
        private const val BEFORE = 20
        private const val AFTER = 2

        /** Seconds. */
        private const val LONGEST_FRAME = .1f

        fun of(replay: MatchReplay) = Playback(maxOf(replay.from, BEFORE_HORN).coerceAtMost(replay.until), replay.until)

        fun saver(replay: MatchReplay) = listSaver<Playback, Any?>(
            save = { listOf(it.at, it.isPlaying, it.speed, it.stopAt) },
            restore = { (at, isPlaying, speed, stopAt) ->
                of(replay).also {
                    it.at = at as Float?
                    it.isPlaying = isPlaying as Boolean
                    it.speed = speed as Float
                    it.stopAt = stopAt as Int?
                }
            },
        )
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
