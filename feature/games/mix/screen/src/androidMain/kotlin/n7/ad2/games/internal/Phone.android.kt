package n7.ad2.games.internal

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.format.DateTimeFormatter
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate

internal actual fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()

internal actual fun decimalText(value: Double, digits: Int): String = "%.${digits}f".format(value)

@Composable
internal actual fun dayTitle(date: LocalDate): String = date.toJavaLocalDate().format(DateTimeFormatter.ofPattern("d MMMM", LocalConfiguration.current.locales[0]))
