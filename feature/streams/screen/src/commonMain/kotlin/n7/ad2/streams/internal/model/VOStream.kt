package n7.ad2.streams.internal.model

import kotlin.time.Instant
import n7.ad2.streams.internal.data.Stream

/** A line may be broken here or after the space that follows. */
private const val BREAK = '\u200B'

/** And here it may not. */
private const val WORD_JOINER = '\u2060'

/** The mark of a command of the chat: "!tg". By the rules of the languages a line is broken after it and never before it. */
private val COMMAND = Regex("""(^|\s)!(?=\S)""")

/**
 * [streamerName] is the login used in urls and the chat, [displayName] is how the streamer writes it.
 * [startedAtMillis] is 0 when Twitch did not say when the stream started.
 * [largeImageUrl] is for the first card, which is as wide as the screen; one size for the others lets the pictures be reused.
 */
internal data class VOStream(
    val title: String,
    val streamerName: String,
    val imageUrl: String,
    val largeImageUrl: String,
    val viewers: Int = 0,
    val displayName: String = streamerName,
    val language: String = "",
    val startedAtMillis: Long = 0,
)

internal fun Stream.toVO() = VOStream(
    title = title.replace(COMMAND, "$BREAK\$1!$WORD_JOINER"),
    streamerName = userLogin,
    imageUrl = thumbnail(width = 640, height = 360),
    largeImageUrl = thumbnail(width = 1280, height = 720),
    viewers = viewerCount,
    displayName = userName.ifEmpty { userLogin },
    language = language,
    startedAtMillis = Instant.parseOrNull(startedAt)?.toEpochMilliseconds() ?: 0,
)

private fun Stream.thumbnail(width: Int, height: Int): String = thumbnailUrl.replace("{width}", "$width").replace("{height}", "$height")
