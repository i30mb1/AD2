package n7.ad2.tournaments.domain.internal

import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** The site writes the time of Moscow without a zone and without a year. */
private val moscow: TimeZone = UtcOffset(hours = 3).asTimeZone()

/** Seconds of the year that brings it closest to [nowSeconds], null when there is no such day or hour. */
internal fun siteTime(day: Int, month: Int, hour: Int, minute: Int, nowSeconds: Long): Long? {
    val year = Instant.fromEpochSeconds(nowSeconds).toLocalDateTime(moscow).year
    return (year - 1..year + 1).mapNotNull { secondsOf(it, month, day, hour, minute) }.minByOrNull { abs(it - nowSeconds) }
}

private fun secondsOf(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long? = try {
    LocalDateTime(year, month, day, hour, minute).toInstant(moscow).epochSeconds
} catch (_: IllegalArgumentException) {
    null
}
