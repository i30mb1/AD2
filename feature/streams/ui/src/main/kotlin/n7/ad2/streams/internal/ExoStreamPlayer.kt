package n7.ad2.streams.internal

import android.content.Context
import android.graphics.Rect
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import n7.ad2.streams.api.StreamPlayer
import n7.ad2.streams.api.VideoSize

/** @param onLayout where the video is, picture in picture grows from there */
@UnstableApi
internal class ExoStreamPlayer(context: Context, private val onLayout: (Rect) -> Unit) : StreamPlayer {

    override var sizes by mutableStateOf(emptyList<VideoSize>())
        private set

    private val player = ExoPlayer.Builder(context).build().apply {
        videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        playWhenReady = true
        addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                sizes = sizesOf(tracks)
            }
        })
    }

    private fun sizesOf(tracks: Tracks): List<VideoSize> = tracks.groups
        .filter { group -> group.type == C.TRACK_TYPE_VIDEO }
        .flatMap { group ->
            (0 until group.length)
                .filter(group::isTrackSupported)
                .map { index -> group.getTrackFormat(index).let { VideoSize(it.height, it.frameRate, key = TrackSelectionOverride(group.mediaTrackGroup, index)) } }
        }

    @Composable
    override fun Video(modifier: Modifier) = AndroidView(
        modifier = modifier,
        factory = { context ->
            PlayerView(context).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                player = this@ExoStreamPlayer.player
                layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ -> onLayout(Rect(left, top, right, bottom)) }
            }
        },
    )

    override fun open(url: String) {
        player.setMediaSource(HlsMediaSource.Factory(DefaultHttpDataSource.Factory()).createMediaSource(MediaItem.fromUri(url.toUri())))
        player.prepare()
    }

    override fun pick(size: VideoSize?) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply {
            if (size == null) clearOverridesOfType(C.TRACK_TYPE_VIDEO) else setOverrideForType(size.key as TrackSelectionOverride)
        }.build()
    }

    override fun play() = player.play()
    override fun pause() = player.pause()
    override fun release() = player.release()
}
