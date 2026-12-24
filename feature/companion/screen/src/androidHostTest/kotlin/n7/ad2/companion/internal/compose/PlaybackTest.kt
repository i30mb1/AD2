package n7.ad2.companion.internal.compose

import androidx.compose.runtime.saveable.SaverScope
import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class PlaybackTest {

    private val playback = Playback.of(replay)

    private fun Playback.run(seconds: Float) = repeat((seconds * 60).toInt()) { advance(1 / 60f) }

    private fun restored(): Playback = with(Playback.saver(replay)) { restore(SaverScope { true }.save(playback)!!)!! }

    @Test
    fun `time away from the screen is not a part of the match`() {
        playback.toggle()
        playback.run(seconds = 1f)
        val before = playback.at!!
        playback.advance(30f)
        assertThat(playback.at!! - before).isAtMost(2f)
    }

    @Test
    fun `the match waits for the finger, also at the very end`() {
        playback.toggle()
        playback.hold()
        playback.seek(replay.until.toFloat())
        playback.run(seconds = 1f)
        assertThat(playback.at).isEqualTo(replay.until.toFloat())
        playback.seek(600f)
        playback.run(seconds = 1f)
        assertThat(playback.at).isEqualTo(600f)
        playback.release()
        playback.run(seconds = 1f)
        assertThat(playback.at!!).isWithin(1f).of(620f)
    }

    @Test
    fun `left at the end it stays there and play begins anew`() {
        playback.toggle()
        playback.hold()
        playback.seek(replay.until.toFloat())
        playback.release()
        playback.run(seconds = 1f)
        assertThat(playback.at).isEqualTo(replay.until.toFloat())
        assertThat(playback.isPlaying).isFalse()
        playback.toggle()
        playback.run(seconds = 1f)
        assertThat(playback.isPlaying).isTrue()
        assertThat(playback.at!!).isWithin(1f).of(20f)
    }

    @Test
    fun `a death in the last second stays on the screen`() {
        playback.show(replay.until - 1)
        playback.run(seconds = 8f)
        assertThat(playback.isPlaying).isFalse()
        assertThat(playback.at).isEqualTo(replay.until.toFloat())
    }

    @Test
    fun `a turned phone goes on with the same death as slowly as before`() {
        playback.show(600)
        playback.run(seconds = 1f)
        val turned = restored()
        assertThat(turned.isPlaying).isTrue()
        assertThat(turned.at).isEqualTo(playback.at)
        turned.run(seconds = 1f)
        assertThat(turned.at!!).isWithin(1f).of(588f)
        turned.run(seconds = 8f)
        assertThat(turned.at).isEqualTo(602f)
    }

    @Test
    fun `the whole match stays the whole match after a turn`() {
        val turned = restored()
        assertThat(turned.at).isNull()
        assertThat(turned.isPlaying).isFalse()
    }
}
