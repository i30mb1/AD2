package n7.ad2.streams.internal.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.time.Clock
import kotlinx.coroutines.delay
import n7.ad2.core.ui.fixedText
import n7.ad2.core.ui.goldText
import n7.ad2.streams.resources.*
import org.jetbrains.compose.resources.stringResource

private const val THOUSAND = 1_000
private const val SHORT_FROM = 10_000
private const val SECOND = 1_000L

/** "9 841" or "48,2 тыс." */
@Composable
internal fun viewersText(viewers: Int): String = if (viewers < SHORT_FROM) {
    goldText(viewers)
} else {
    stringResource(Res.string.streams_viewers_thousands, fixedText((viewers.toFloat() / THOUSAND).toDouble(), 1))
}

/** "5:41:12" from the start of the stream until [nowMillis], empty when the start is unknown. */
internal fun uptimeText(startedAtMillis: Long, nowMillis: Long): String {
    if (startedAtMillis <= 0) return ""
    val seconds = ((nowMillis - startedAtMillis) / SECOND).coerceAtLeast(0)
    fun twoDigits(value: Long) = value.toString().padStart(2, '0')
    return "${seconds / 3600}:${twoDigits(seconds / 60 % 60)}:${twoDigits(seconds % 60)}"
}

/** Current time, ticking every second while it is on the screen. */
@Composable
internal fun rememberNowMillis(): Long {
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SECOND)
            now = Clock.System.now().toEpochMilliseconds()
        }
    }
    return now
}
