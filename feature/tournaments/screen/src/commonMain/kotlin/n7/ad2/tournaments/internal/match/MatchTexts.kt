package n7.ad2.tournaments.internal.match

import kotlin.math.roundToLong
import n7.ad2.tournaments.internal.dayAndTime

/** Empty when the time is unknown or is not a time at all. */
internal fun dateText(seconds: Long): String = if (seconds in 1..YEAR_9999) dayAndTime(seconds) else ""

/** "20:34" */
internal fun durationText(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

/** "4.25", with a point in every language. */
internal fun kdaText(kda: Double): String {
    // 0.575 * 100 is a little less than 57.5, the tail must not decide
    val hundredths = ((kda * 100_000_000).roundToLong() / 1_000_000.0).roundToLong()
    return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
}

private const val YEAR_9999 = 253_402_300_799
