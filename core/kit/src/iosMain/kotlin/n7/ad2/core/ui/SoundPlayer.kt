package n7.ad2.core.ui

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVFAudio.*
import platform.AVFoundation.*
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL

/** One sound from the internet at a time. Call from the main thread: the listeners come back on it. */
@OptIn(ExperimentalForeignApi::class)
class SoundPlayer {

    private var player: AVPlayer? = null
    private var onEnd: List<Any> = emptyList()

    /** Why the sound can not be played, in the language of the phone. */
    val problem: String? get() = player?.currentItem?.error?.localizedDescription

    /** @return false - no sound (no internet, a broken link) */
    suspend fun prepare(url: String): Boolean {
        release()
        val address = NSURL.URLWithString(url) ?: return false
        val line = AVPlayerItem(address)
        player = AVPlayer(line)
        while (line.status == AVPlayerItemStatusUnknown) delay(CHECK_MS)
        return line.status == AVPlayerItemStatusReadyToPlay
    }

    /** From the start, [onDone] is called when it is over. */
    fun play(onDone: () -> Unit) {
        val player = player ?: return onDone()
        // it was asked for: it is heard with the ring switch off too, over the music of the player
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, withOptions = AVAudioSessionCategoryOptionMixWithOthers, error = null)
        forgetEnd()
        // the internet may be gone in the middle of the sound: it is over too
        onEnd = listOf(AVPlayerItemDidPlayToEndTimeNotification, AVPlayerItemFailedToPlayToEndTimeNotification).map { event ->
            NSNotificationCenter.defaultCenter.addObserverForName(event, player.currentItem, NSOperationQueue.mainQueue) { onDone() }
        }
        player.seekToTime(CMTimeMake(value = 0, timescale = 1))
        player.play()
    }

    fun stop() {
        player?.pause()
    }

    /** The played part of the sound, from 0 to 1. */
    fun progress(): Float {
        val line = player?.currentItem ?: return 0f
        // the length may be unknown, then the part is not a number
        val part = CMTimeGetSeconds(line.currentTime()) / CMTimeGetSeconds(line.duration)
        return if (part > 0) part.coerceAtMost(1.0).toFloat() else 0f
    }

    fun release() {
        forgetEnd()
        player?.pause()
        player = null
    }

    private fun forgetEnd() {
        onEnd.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
        onEnd = emptyList()
    }

    private companion object {
        const val CHECK_MS = 50L
    }
}
