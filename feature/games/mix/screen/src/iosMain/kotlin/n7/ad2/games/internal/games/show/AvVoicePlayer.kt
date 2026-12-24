package n7.ad2.games.internal.games.show

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVFAudio.*
import platform.AVFoundation.*
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL

@OptIn(ExperimentalForeignApi::class)
internal class AvVoicePlayer : VoicePlayer {

    private var player: AVPlayer? = null
    private var onEnd: Any? = null

    override suspend fun prepare(url: String): Boolean {
        release()
        val address = NSURL.URLWithString(url) ?: return false
        val line = AVPlayerItem(address)
        player = AVPlayer(line)
        while (line.status == AVPlayerItemStatusUnknown) delay(CHECK_MS)
        return line.status == AVPlayerItemStatusReadyToPlay
    }

    override fun play(onDone: () -> Unit) {
        val player = player ?: return onDone()
        // the line is the question: it is heard with the ring switch off too, over the music of the player
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, withOptions = AVAudioSessionCategoryOptionMixWithOthers, error = null)
        forgetEnd()
        onEnd = NSNotificationCenter.defaultCenter.addObserverForName(AVPlayerItemDidPlayToEndTimeNotification, player.currentItem, NSOperationQueue.mainQueue) { onDone() }
        player.seekToTime(CMTimeMake(value = 0, timescale = 1))
        player.play()
    }

    override fun stop() {
        player?.pause()
    }

    override fun release() {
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
