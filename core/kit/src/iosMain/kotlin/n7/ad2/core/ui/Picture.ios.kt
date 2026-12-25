package n7.ad2.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.jetbrains.skia.Image as SkiaImage
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfURL

/** The pictures that were on the screen lately: a list that is scrolled back does not blink. */
private val pictures = LinkedHashMap<String, Kept>()

private class Kept(val picture: ImageBitmap, val since: Instant = Clock.System.now())

private fun isOld(since: Instant): Boolean = Clock.System.now() - since > CHANGES_IN

private fun remembered(path: String, picture: ImageBitmap) {
    // the new one goes to the end: the first ones are forgotten
    pictures.remove(path)
    pictures[path] = Kept(picture)
    if (pictures.size > PICTURES) pictures.remove(pictures.keys.first())
}

/** [picture] is null while it is on its way and, when [isOver], if it will never come. */
private class Search(val picture: ImageBitmap?, val isOver: Boolean = picture != null)

@Composable
actual fun Picture(source: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale, alignment: Alignment, colorFilter: ColorFilter?, placeholder: Painter?, error: Painter?, isChanging: Boolean) {
    val place = source.removePrefix(ASSETS)
    val search by produceState(Search(pictures[place]?.picture), place) {
        val kept = pictures[place]
        val picture = if (kept != null && !(isChanging && isOld(kept.since))) {
            kept.picture
        } else {
            withContext(Dispatchers.IO) { if (':' in place) fromInternet(place, isChanging) else readPicture(assetFile(place)) }?.also { remembered(place, it) } ?: kept?.picture
        }
        value = Search(picture, isOver = true)
    }
    val bitmap = search.picture
    val painter = if (bitmap != null) remember(bitmap) { smooth(bitmap) } else if (search.isOver) error else placeholder
    if (painter == null) Box(modifier) else Image(painter, contentDescription, modifier, alignment = alignment, contentScale = contentScale, colorFilter = colorFilter)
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
actual fun rememberRender(url: String): Render {
    val picture by produceState<ImageBitmap?>(null, url) {
        value = null
        value = withContext(Dispatchers.IO) { fromInternet(url) }
    }
    val bitmap = picture ?: return remember { Render(Nothing, isLoaded = false) }
    return remember(bitmap) { Render(smooth(bitmap), isLoaded = true) }
}

private object Nothing : Painter() {
    override val intrinsicSize = Size.Unspecified
    override fun DrawScope.onDraw() = Unit
}

/** It is kept on the phone, the next time the internet is not needed. An old one that changes is only for the time without it. */
private fun fromInternet(url: String, isChanging: Boolean = false): ImageBitmap? {
    val file = renderFile(url)
    if (isChanging && isOld(file)) return download(url) ?: readPicture(file)
    return readPicture(file) ?: download(url)
}

private fun isOld(file: Path): Boolean = FileSystem.SYSTEM.metadataOrNull(file)?.lastModifiedAtMillis?.let { isOld(Instant.fromEpochMilliseconds(it)) } ?: true

private fun renderFile(url: String): Path =
    (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String).toPath() / "renders" / url.substringAfter("://").replace('/', '_')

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

private const val PICTURES = 200

/** Twitch draws the picture of a stream again about once in five minutes. */
private val CHANGES_IN = 5.minutes
