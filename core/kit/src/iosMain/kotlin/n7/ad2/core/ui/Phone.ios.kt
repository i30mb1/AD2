package n7.ad2.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSBundle
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSNumberFormatterRoundHalfUp
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UIKit.UIApplication

/** The swipe from the edge of the screen. */
@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) =
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled, onBackCompleted = onBack)

/** A page slides over another one and for a moment both of them ask for the screen: it may go out after the last one. */
private var asking = 0

@Composable
actual fun KeepScreenOn(isOn: Boolean) = DisposableEffect(isOn) {
    if (isOn) UIApplication.sharedApplication.idleTimerDisabled = ++asking > 0
    onDispose { if (isOn) UIApplication.sharedApplication.idleTimerDisabled = --asking > 0 }
}

/** Xcode puts the folders of core/database/src/main/assets that are needed into "assets" of the app. */
internal fun assetFile(path: String): Path = "${NSBundle.mainBundle.resourcePath}/assets/$path".toPath()

@Composable
actual fun rememberAssetReader(): (path: String) -> String? = remember {
    { path ->
        try {
            FileSystem.SYSTEM.read(assetFile(path)) { readUtf8() }
        } catch (_: IOException) {
            null
        }
    }
}

// ---- numbers and days

@Composable
actual fun goldText(gold: Int): String = remember(gold) {
    val formatter = NSNumberFormatter().apply { numberStyle = NSNumberFormatterDecimalStyle }
    formatter.stringFromNumber(NSNumber(int = gold)) ?: "$gold"
}

actual fun fixedText(value: Double, digits: Int): String {
    val formatter = NSNumberFormatter().apply {
        numberStyle = NSNumberFormatterDecimalStyle
        minimumFractionDigits = digits.toULong()
        maximumFractionDigits = digits.toULong()
        roundingMode = NSNumberFormatterRoundHalfUp
    }
    return formatter.stringFromNumber(NSNumber(double = value)) ?: "$value"
}

actual fun daysSince(millis: Long): Int {
    val calendar = NSCalendar.currentCalendar
    val from = calendar.startOfDayForDate(date(millis))
    val to = calendar.startOfDayForDate(NSDate())
    return calendar.components(NSCalendarUnitDay, from, to, 0u).day.toInt()
}

@Composable
actual fun dateText(millis: Long): String = remember(millis) {
    NSDateFormatter().apply { setLocalizedDateFormatFromTemplate("dMMMM") }.stringFromDate(date(millis))
}

@Composable
actual fun shortDayText(day: String): String = remember(day) {
    // the numbers of the file do not depend on the calendar and the language of the phone
    val file = NSDateFormatter().apply {
        locale = NSLocale("en_US_POSIX")
        dateFormat = "yyyy-MM-dd"
    }
    file.dateFromString(day)?.let { NSDateFormatter().apply { setLocalizedDateFormatFromTemplate("dMMM") }.stringFromDate(it) } ?: day
}

actual fun fullDateText(millis: Long): String =
    NSDateFormatter().apply { dateStyle = NSDateFormatterMediumStyle }.stringFromDate(date(millis))

private fun date(millis: Long) = NSDate.dateWithTimeIntervalSince1970(millis / 1000.0)
