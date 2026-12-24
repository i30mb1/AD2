package n7.ad2.games.internal.games.show

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

internal class MediaVoicePlayer : VoicePlayer {

    private var player: MediaPlayer? = null

    override suspend fun prepare(url: String): Boolean {
        release()
        val media = MediaPlayer()
        player = media
        return suspendCancellableCoroutine { continuation ->
            media.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            media.setOnPreparedListener { if (continuation.isActive) continuation.resume(true) }
            media.setOnErrorListener { _, _, _ ->
                if (continuation.isActive) continuation.resume(false)
                true
            }
            continuation.invokeOnCancellation { release() }
            runCatching {
                media.setDataSource(url)
                media.prepareAsync()
            }.onFailure { if (continuation.isActive) continuation.resume(false) }
        }
    }

    override fun play(onDone: () -> Unit) {
        val media = player ?: return onDone()
        media.setOnCompletionListener { onDone() }
        runCatching {
            media.seekTo(0)
            media.start()
        }.onFailure { onDone() }
    }

    override fun stop() {
        runCatching { player?.takeIf { it.isPlaying }?.pause() }
    }

    override fun release() {
        player?.release()
        player = null
    }
}
