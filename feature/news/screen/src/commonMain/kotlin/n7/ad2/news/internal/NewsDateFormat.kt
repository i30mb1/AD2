package n7.ad2.news.internal

import kotlin.time.Clock

/** "7 окт" for this year, "7 окт 2025" for older news; empty when the date is unknown. */
internal fun formatShortNewsDate(seconds: Long): String {
    if (seconds <= 0) return ""
    val isThisYear = formatDay(seconds, "yyyy") == formatDay(Clock.System.now().epochSeconds, "yyyy")
    return formatDay(seconds, if (isThisYear) "d MMM" else "d MMM yyyy").replace(".", "")
}

/** "15 сентября 2026" for the article header; empty when the date is unknown. */
internal fun formatLongNewsDate(seconds: Long): String = if (seconds <= 0) "" else formatDay(seconds, "d MMMM yyyy")
