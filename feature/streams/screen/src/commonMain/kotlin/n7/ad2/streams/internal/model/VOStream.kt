package n7.ad2.streams.internal.model

import kotlin.time.Instant
import n7.ad2.streams.internal.data.Stream

private const val THUMBNAIL_WIDTH = 640
private const val THUMBNAIL_HEIGHT = 360

/**
 * [streamerName] is the login used in urls and the chat, [displayName] is how the streamer writes it.
 * [startedAtMillis] is 0 when Twitch did not say when the stream started.
 */
internal data class VOStream(
    val title: String,
    val streamerName: String,
    val imageUrl: String,
    val viewers: Int = 0,
    val displayName: String = streamerName,
    val language: String = "",
    val startedAtMillis: Long = 0,
)

internal fun Stream.toVO() = VOStream(
    title = title,
    streamerName = userLogin,
    // the first card is as wide as the screen, one size for every card lets the pictures be reused
    imageUrl = thumbnailUrl.replace("{width}", "$THUMBNAIL_WIDTH").replace("{height}", "$THUMBNAIL_HEIGHT"),
    viewers = viewerCount,
    displayName = userName.ifEmpty { userLogin },
    language = language,
    startedAtMillis = Instant.parseOrNull(startedAt)?.toEpochMilliseconds() ?: 0,
)
