package n7.ad2.streams.internal.model

import n7.ad2.streams.api.VideoSize

private const val HIGH_FRAME_RATE = 50f

/** One line of the quality list, [size] is null for the automatic choice. */
internal class Quality(val label: String, val size: VideoSize?)

/** [auto] and every size of the video, the biggest first: 1080p60, 720p60, 480p... */
internal fun qualities(sizes: List<VideoSize>, auto: String): List<Quality> = listOf(Quality(auto, null)) + sizes
    .filter { it.height > 0 }
    .sortedWith(compareByDescending<VideoSize> { it.height }.thenByDescending { it.frameRate })
    .map { size -> Quality("${size.height}p" + if (size.frameRate >= HIGH_FRAME_RATE) "60" else "", size) }
    .distinctBy { it.label }
