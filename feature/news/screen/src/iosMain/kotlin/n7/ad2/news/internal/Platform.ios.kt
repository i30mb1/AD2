package n7.ad2.news.internal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UIKit.UIActivityViewController
import platform.UIKit.popoverPresentationController

/** To make one is slower than to write a hundred dates with it. Only the main thread asks for them. */
private val formatters = HashMap<String, NSDateFormatter>()

internal actual fun formatDay(seconds: Long, pattern: String): String =
    formatters.getOrPut(pattern) { NSDateFormatter().apply { dateFormat = pattern } }.stringFromDate(NSDate.dateWithTimeIntervalSince1970(seconds.toDouble()))

internal actual fun pictureAddress(url: String): String = if (url.startsWith("http://")) "https://${url.substringAfter("://")}" else url

/** The page of the system has no title of its own. */
@Composable
internal actual fun rememberShare(title: String): (subject: String, text: String) -> Unit {
    val screen = LocalUIViewController.current
    return remember(screen) {
        { _, text ->
            val share = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
            // on an iPad it is a bubble that must know where it grows from
            share.popoverPresentationController?.sourceView = screen.view
            screen.presentViewController(share, animated = true, completion = null)
        }
    }
}
