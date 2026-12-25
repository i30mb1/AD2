package n7.ad2.tournaments.internal

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.localeIdentifier

internal actual fun dayAndTime(seconds: Long): String {
    val formatter = NSDateFormatter().apply {
        // by its name only: the current one also has the switch of the 24 hours, and "HH" is not obeyed then
        locale = NSLocale(NSLocale.currentLocale.localeIdentifier)
        dateFormat = "d MMM, HH:mm"
    }
    return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(seconds.toDouble()))
}
