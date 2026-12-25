package n7.ad2.core.ui

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVFAudio.*
import platform.AVFoundation.*
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL

/** One sound from the internet at a time. Call from the main thread: the listeners come back on it. */
@OptIn(ExperimentalForeignApi::class)
class SoundPlayer {

    private var player: AVPlayer? = null
    private var onEnd: Any? = null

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
        onEnd = NSNotificationCenter.defaultCenter.addObserverForName(AVPlayerItemDidPlayToEndTimeNotification, player.currentItem, NSOperationQueue.mainQueue) { onDone() }
        player.seekToTime(CMTimeMake(value = 0, timescale = 1))
        player.play()
    }

    fun stop() {
        player?.pause()
    }

    fun release() {
        forgetEnd()
        player?.pause()
        player = null
    }

    private fun forgetEnd() {
        onEnd?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        onEnd = null
    }

    private companion object {
        const val CHECK_MS = 50L
    }
}
