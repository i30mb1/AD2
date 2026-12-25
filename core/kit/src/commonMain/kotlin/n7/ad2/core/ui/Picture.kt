package n7.ad2.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import n7.ad2.core.kit.resources.Res
import n7.ad2.core.kit.resources.square_error_placeholder
import n7.ad2.core.kit.resources.square_placeholder
import org.jetbrains.compose.resources.painterResource

/** How Android calls the files that come with the app, the data of the heroes and the items has their addresses. */
internal const val ASSETS = "file:///android_asset/"

/**
 * @param source a file that comes with the app, by its path inside of core/database/src/main/assets or by its whole address, or a picture in the internet
 * @param placeholder is there until the picture comes
 * @param error stays when it never does
 * @param isChanging the address stays and the picture behind it does not: one older than a few minutes is loaded again. Android is told it by the server
 */
@Composable
expect fun Picture(
    source: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
    colorFilter: ColorFilter? = null,
    placeholder: Painter? = null,
    error: Painter? = null,
    isChanging: Boolean = false,
)

@Composable
fun squarePlaceholder(): Painter = painterResource(Res.drawable.square_placeholder)

/** The same one with red letters: the picture will not come. */
@Composable
fun squareErrorPlaceholder(): Painter = painterResource(Res.drawable.square_error_placeholder)

/** A picture from the internet in its full size: before it comes [isLoaded] is false. */
class Render(val painter: Painter, val isLoaded: Boolean)

@Composable
expect fun rememberRender(url: String): Render
