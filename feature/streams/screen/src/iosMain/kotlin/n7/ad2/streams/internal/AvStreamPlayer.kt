package n7.ad2.streams.internal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import n7.ad2.streams.api.StreamPlayer
import n7.ad2.streams.api.StreamsRequest
import n7.ad2.streams.api.VideoSize
import n7.ad2.streams.internal.data.PlaylistSize
import n7.ad2.streams.internal.data.sizesOf
import platform.AVFAudio.*
import platform.AVFoundation.*
import platform.CoreGraphics.CGRectZero
import platform.CoreGraphics.CGSizeMake
import platform.CoreMedia.kCMTimePositiveInfinity
import platform.Foundation.NSNotification
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.QuartzCore.CATransaction
import platform.UIKit.UIApplication
import platform.UIKit.UIView

/** The player of the system takes the size by itself, no bigger than the picked one. */
@OptIn(ExperimentalForeignApi::class)
internal class AvStreamPlayer : StreamPlayer {

    private val scope = MainScope()
    private val player = AVPlayer()
    private val session = AVAudioSession.sharedInstance()
    private var picked: PlaylistSize? = null
    private var sizesJob: Job? = null

    /** The page wants the video to go: it is on the screen. */
    private var isWanted = false

    override var sizes by mutableStateOf(emptyList<VideoSize>())
        private set

    private val listeners = listOf(
        listen(AVAudioSessionInterruptionNotification) { note ->
            // a call or an alarm is over
            if (note.number(AVAudioSessionInterruptionTypeKey) == AVAudioSessionInterruptionTypeEnded) goOn(isBehind = true)
        },
        listen(AVAudioSessionRouteChangeNotification) { note ->
            // the system stops the video when the headphones are taken off, there is no button to start it again
            if (note.number(AVAudioSessionRouteChangeReasonKey) == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) {
                scope.launch {
                    delay(ROUTE_MILLIS)
                    if (player.rate == 0f) goOn(isBehind = true)
                }
            }
        },
    )

    init {
        Screen.keepOn()
    }

    private fun listen(name: String?, onNote: (NSNotification) -> Unit): Any =
        NSNotificationCenter.defaultCenter.addObserverForName(name, null, NSOperationQueue.mainQueue) { note -> note?.let(onNote) }

    private fun NSNotification.number(key: String?): ULong? = (userInfo?.get(key) as? NSNumber)?.unsignedLongValue

    @Composable
    override fun Video(modifier: Modifier) = UIKitView(
        factory = { VideoView(player) },
        modifier = modifier,
        // the touches are for the page over it
        properties = UIKitInteropProperties(interactionMode = null, isNativeAccessibilityEnabled = false),
    )

    override fun open(url: String) {
        val address = NSURL.URLWithString(url) ?: return
        player.replaceCurrentItemWithPlayerItem(AVPlayerItem(address))
        limitSize()
        goOn(isBehind = false)
        sizesJob?.cancel()
        sizesJob = scope.launch {
            // the player does not tell the sizes, without them it goes on by itself
            try {
                sizes = sizesOf(loadText(StreamsRequest(url))).map { VideoSize(it.height, it.frameRate, key = it) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                sizes = emptyList()
            }
        }
    }

    override fun pick(size: VideoSize?) {
        picked = size?.key as PlaylistSize?
        limitSize()
    }

    private fun limitSize() {
        val line = player.currentItem ?: return
        val size = picked
        // zeros are no limits
        line.preferredMaximumResolution = if (size == null) CGSizeMake(0.0, 0.0) else CGSizeMake(size.width.toDouble(), size.height.toDouble())
        line.preferredPeakBitRate = size?.bandwidth?.toDouble() ?: 0.0
    }

    override fun play() {
        isWanted = true
        // at the start there is nothing to be behind of
        goOn(isBehind = player.currentItem != null)
    }

    override fun pause() {
        isWanted = false
        player.pause()
    }

    /** @param isBehind it stopped for a while: to what is on now, not to what was on then */
    private fun goOn(isBehind: Boolean) {
        if (!isWanted) return
        // it is watched on purpose: it is heard with the ring switch off too
        session.setCategory(AVAudioSessionCategoryPlayback, error = null)
        session.setActive(true, error = null)
        if (isBehind) player.seekToTime(kCMTimePositiveInfinity.readValue())
        player.play()
    }

    override fun release() {
        isWanted = false
        scope.cancel()
        listeners.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        // the music that played before goes on
        session.setActive(false, withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, error = null)
        Screen.letGo()
    }

    private companion object {
        const val ROUTE_MILLIS = 500L
    }
}

/** It does not go dark while there is a player: a new page may come before the old one is gone. */
private object Screen {
    private var players = 0
    private var wasOn = false

    fun keepOn() {
        // somebody else may want it too
        if (players++ == 0) wasOn = UIApplication.sharedApplication.idleTimerDisabled
        UIApplication.sharedApplication.idleTimerDisabled = true
    }

    fun letGo() {
        if (--players == 0) UIApplication.sharedApplication.idleTimerDisabled = wasOn
    }
}

/** The whole picture in the middle of the view. */
@OptIn(ExperimentalForeignApi::class)
private class VideoView(player: AVPlayer) : UIView(frame = CGRectZero.readValue()) {

    private val video: AVPlayerLayer = AVPlayerLayer.playerLayerWithPlayer(player)

    init {
        layer.addSublayer(video)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        // a layer moves to its new place slowly by itself
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        video.frame = bounds
        CATransaction.commit()
    }
}
