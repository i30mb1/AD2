package n7.ad2.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale

/** How Android calls the files that come with the app, the data of the heroes and the items has their addresses. */
internal const val ASSETS = "file:///android_asset/"

/**
 * @param source a file that comes with the app, by its path inside of core/database/src/main/assets or by its whole address, or a picture in the internet
 * @param placeholder is there until the picture comes
 * @param error stays when it never does
 */
@Composable
expect fun Picture(
    source: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    colorFilter: ColorFilter? = null,
    placeholder: Painter? = null,
    error: Painter? = null,
)

/** A picture from the internet in its full size: before it comes [isLoaded] is false. */
class Render(val painter: Painter, val isLoaded: Boolean)

@Composable
expect fun rememberRender(url: String): Render
