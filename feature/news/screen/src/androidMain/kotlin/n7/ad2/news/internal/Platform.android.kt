package n7.ad2.news.internal

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal actual fun formatDay(seconds: Long, pattern: String): String =
    Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern(pattern))

internal actual fun pictureAddress(url: String): String = url

@Composable
internal actual fun rememberShare(title: String): (subject: String, text: String) -> Unit {
    val context = LocalContext.current
    return remember(context, title) {
        { subject, text ->
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text)
            context.startActivity(Intent.createChooser(send, title))
        }
    }
}
