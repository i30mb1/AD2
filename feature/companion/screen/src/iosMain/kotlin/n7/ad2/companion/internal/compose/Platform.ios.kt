package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import n7.ad2.companion.engine.Signal
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.jetbrains.skia.Image as SkiaImage
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.isLowPowerModeEnabled
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

@Composable
internal actual fun KeepScreenOn(isOn: Boolean) = DisposableEffect(isOn) {
    UIApplication.sharedApplication.idleTimerDisabled = isOn
    onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
}

/** The app is dark as a whole, its status bar is light by itself; the light alert is short. */
@Composable
internal actual fun BarIcons(isLight: Boolean) = Unit

/** The swipe from the edge of the screen. */
@Composable
internal actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) =
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled, onBackCompleted = onBack)

/** The iPhone has only short knocks for an app, so each signal is a few of them. */
@Composable
internal actual fun rememberShake(): (Signal) -> Unit = remember {
    val generator = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy);
    { signal ->
        CoroutineScope(Dispatchers.Main).launch {
            repeat(if (signal is Signal.Rune) 6 else 3) { knock ->
                generator.impactOccurred()
                delay(if (knock == 2) PAUSE else KNOCK)
            }
        }
    }
}

@Composable
internal actual fun rememberIsMotionWanted(): () -> Boolean =
    remember { { !UIAccessibilityIsReduceMotionEnabled() && !NSProcessInfo.processInfo.isLowPowerModeEnabled() } }

internal actual fun Modifier.systemGestureExclusion(): Modifier = this

// ---- pictures

/** The pictures that were on the screen lately: a list that is scrolled back does not blink. */
private val pictures = LinkedHashMap<String, ImageBitmap>()

private fun remembered(path: String, picture: ImageBitmap) {
    pictures[path] = picture
    if (pictures.size > PICTURES) pictures.remove(pictures.keys.first())
}

/** Xcode puts the folders of core/database/src/main/assets that are needed into "assets" of the app. */
private fun assetFile(path: String): Path = "${NSBundle.mainBundle.resourcePath}/assets/$path".toPath()

@Composable
internal actual fun AssetImage(path: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale, colorFilter: ColorFilter?) {
    val picture by produceState(pictures[path], path) {
        value = pictures[path] ?: withContext(Dispatchers.IO) { readPicture(assetFile(path)) }?.also { remembered(path, it) }
    }
    val bitmap = picture
    if (bitmap == null) Box(modifier) else Image(remember(bitmap) { smooth(bitmap) }, contentDescription, modifier, contentScale = contentScale, colorFilter = colorFilter)
}

/** The pictures are bigger than their places: without it their edges are jagged. */
private fun smooth(bitmap: ImageBitmap): Painter = BitmapPainter(bitmap, filterQuality = FilterQuality.High)

private fun readPicture(file: Path): ImageBitmap? = try {
    decode(FileSystem.SYSTEM.read(file) { readByteArray() })
} catch (_: IOException) {
    null
}

private fun decode(bytes: ByteArray): ImageBitmap? = try {
    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
} catch (_: IllegalArgumentException) {
    null
}

@Composable
internal actual fun rememberAssetReader(): (path: String) -> String? = remember {
    { path ->
        try {
            FileSystem.SYSTEM.read(assetFile(path)) { readUtf8() }
        } catch (_: IOException) {
            null
        }
    }
}

/** It is kept on the phone: the next match with the hero does not need the internet for it. */
@Composable
internal actual fun rememberRender(url: String): Render {
    val picture by produceState<ImageBitmap?>(null, url) {
        value = null
        value = withContext(Dispatchers.IO) { readPicture(renderFile(url)) ?: download(url) }
    }
    val bitmap = picture ?: return remember { Render(Nothing, isLoaded = false) }
    return remember(bitmap) { Render(smooth(bitmap), isLoaded = true) }
}

private object Nothing : Painter() {
    override val intrinsicSize = Size.Unspecified
    override fun DrawScope.onDraw() = Unit
}

private fun renderFile(url: String): Path =
    (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String).toPath() / "renders" / url.substringAfterLast('/')

private fun download(url: String): ImageBitmap? {
    val bytes = NSURL.URLWithString(url)?.let { NSData.dataWithContentsOfURL(it) }?.toByteString()?.toByteArray() ?: return null
    val picture = decode(bytes) ?: return null
    try {
        val file = renderFile(url)
        FileSystem.SYSTEM.createDirectories(checkNotNull(file.parent))
        FileSystem.SYSTEM.write(file) { write(bytes) }
    } catch (_: IOException) {
        // no space left: it is loaded again the next time
    }
    return picture
}

// ---- numbers and days

@Composable
internal actual fun goldText(gold: Int): String = remember(gold) {
    val formatter = NSNumberFormatter().apply { numberStyle = NSNumberFormatterDecimalStyle }
    formatter.stringFromNumber(NSNumber(int = gold)) ?: "$gold"
}

internal actual fun daysSince(millis: Long): Int {
    val calendar = NSCalendar.currentCalendar
    val from = calendar.startOfDayForDate(date(millis))
    val to = calendar.startOfDayForDate(NSDate())
    return calendar.components(NSCalendarUnitDay, from, to, 0u).day.toInt()
}

@Composable
internal actual fun dateText(millis: Long): String = remember(millis) {
    NSDateFormatter().apply { setLocalizedDateFormatFromTemplate("dMMMM") }.stringFromDate(date(millis))
}

private fun date(millis: Long) = NSDate.dateWithTimeIntervalSince1970(millis / 1000.0)

private const val PICTURES = 120
private const val KNOCK = 60L
private const val PAUSE = 180L
