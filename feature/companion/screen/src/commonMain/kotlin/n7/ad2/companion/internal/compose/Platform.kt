package n7.ad2.companion.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import n7.ad2.companion.engine.Signal

// What the screens ask of the phone, each system does it in its own way.

@Composable
internal expect fun KeepScreenOn(isOn: Boolean)

/** The screens are dark in both themes of the app, so are the bars: [isLight] only under the light alert. */
@Composable
internal expect fun BarIcons(isLight: Boolean)

@Composable
internal expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Shakes the phone, each kind of a signal in its own way. */
@Composable
internal expect fun rememberShake(): (Signal) -> Unit

/** False when the phone saves the battery or its owner has switched the animations off. */
@Composable
internal expect fun rememberIsMotionWanted(): () -> Boolean

/** The edge of the phone belongs to this place, a drag from it does not go back. */
internal expect fun Modifier.systemGestureExclusion(): Modifier

/** A picture that comes with the app, [path] is inside of core/database/src/main/assets. */
@Composable
internal expect fun AssetImage(path: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale, colorFilter: ColorFilter? = null)

/** The text of a file that comes with the app, null when there is no such file. Blocks. */
@Composable
internal expect fun rememberAssetReader(): (path: String) -> String?

/** A picture from the internet in its full size: before it comes [isLoaded] is false. */
internal class Render(val painter: Painter, val isLoaded: Boolean)

@Composable
internal expect fun rememberRender(url: String): Render

/** "2,450" as they write it in the language of the phone. */
@Composable
internal expect fun goldText(gold: Int): String

/** How many midnights have passed since [millis]. */
internal expect fun daysSince(millis: Long): Int

/** "15 November" as they write it in the language of the phone. */
@Composable
internal expect fun dateText(millis: Long): String
