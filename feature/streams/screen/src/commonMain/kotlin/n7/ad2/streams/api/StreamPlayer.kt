package n7.ad2.streams.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier

/** The player of the phone for one page, all of it is called on the main thread. */
@Stable
interface StreamPlayer {

    /** Sizes the stream comes in, in any order. Empty until they are known, a change is seen by the composition. */
    val sizes: List<VideoSize>

    @Composable
    fun Video(modifier: Modifier)

    /** [url] is the list of the stream in all its sizes. */
    fun open(url: String)

    /** Null leaves it to the player. */
    fun pick(size: VideoSize?)

    fun play()
    fun pause()

    /** The page is closed. */
    fun release()
}

/** @param key tells the size apart from the others, only the player knows what it is */
data class VideoSize(val height: Int, val frameRate: Float, val key: Any)
