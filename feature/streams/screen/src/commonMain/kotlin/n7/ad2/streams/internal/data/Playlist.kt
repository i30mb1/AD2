package n7.ad2.streams.internal.data

private const val STREAM = "#EXT-X-STREAM-INF:"
private val quoted = Regex("\"[^\"]*\"")

/** @param bandwidth at the most, bits a second */
internal data class PlaylistSize(val width: Int, val height: Int, val frameRate: Float, val bandwidth: Int)

/**
 * Sizes of the video in an HLS list, for the player that does not tell them by itself. A line of it:
 * `#EXT-X-STREAM-INF:BANDWIDTH=3422999,RESOLUTION=1280x720,CODECS="avc1.4D401F,mp4a.40.2",VIDEO="720p60",FRAME-RATE=60.000`.
 * Broken lines and the sound without a picture are left out.
 */
internal fun sizesOf(playlist: String): List<PlaylistSize> = playlist.lineSequence()
    .filter { it.startsWith(STREAM) }
    .mapNotNull { line ->
        // there are commas inside of the quotes
        val values = line.removePrefix(STREAM).replace(quoted, "").split(',').associate { it.substringBefore('=').trim() to it.substringAfter('=', "").trim() }
        val (width, height) = values["RESOLUTION"].orEmpty().split('x').map { it.toIntOrNull() ?: 0 }.takeIf { it.size == 2 } ?: return@mapNotNull null
        val bandwidth = values["BANDWIDTH"]?.toIntOrNull() ?: 0
        if (width <= 0 || height <= 0 || bandwidth <= 0) return@mapNotNull null
        PlaylistSize(width, height, values["FRAME-RATE"]?.toFloatOrNull() ?: 0f, bandwidth)
    }
    .toList()
