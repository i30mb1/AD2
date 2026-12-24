package n7.ad2.games.internal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.datetime.LocalDate
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSNumberFormatterRoundHalfUp
import platform.Foundation.NSProcessInfo

internal actual fun elapsedRealtime(): Long = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()

internal actual fun decimalText(value: Double, digits: Int): String {
    val formatter = NSNumberFormatter().apply {
        numberStyle = NSNumberFormatterDecimalStyle
        usesGroupingSeparator = false
        minimumFractionDigits = digits.toULong()
        maximumFractionDigits = digits.toULong()
        roundingMode = NSNumberFormatterRoundHalfUp
    }
    return formatter.stringFromNumber(NSNumber(double = value)) ?: "$value"
}

@Composable
internal actual fun dayTitle(date: LocalDate): String = remember(date) {
    val components = NSDateComponents().apply {
        year = date.year.toLong()
        month = (date.month.ordinal + 1).toLong()
        day = date.day.toLong()
    }
    val day = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian).dateFromComponents(components)
    day?.let { NSDateFormatter().apply { dateFormat = "d MMMM" }.stringFromDate(it) } ?: "$date"
}
