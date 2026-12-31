package n7.ad2.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import java.io.IOException
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

@Composable
actual fun KeepScreenOn(isOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isOn) {
        view.keepScreenOn = isOn
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
actual fun rememberAssetReader(): (path: String) -> String? {
    val assets = LocalContext.current.assets
    return remember(assets) {
        { path ->
            try {
                assets.open(path).use { it.readBytes().decodeToString() }
            } catch (_: IOException) {
                null
            }
        }
    }
}

@Composable
actual fun goldText(gold: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(gold, locale) { NumberFormat.getIntegerInstance(locale).format(gold) }
}

actual fun fixedText(value: Double, digits: Int): String = "%.${digits}f".format(value)

actual fun daysSince(millis: Long): Int = ChronoUnit.DAYS.between(day(millis), LocalDate.now()).toInt()

@Composable
actual fun dateText(millis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale).format(day(millis))
}

@Composable
actual fun shortDayText(day: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale).format(LocalDate.parse(day))
}

actual fun fullDateText(millis: Long): String = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(Date(millis))

private fun day(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
