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
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToFile
import platform.posix.memcpy

/** The pictures that were on the screen lately: a list that is scrolled back does not blink. */
private val pictures = Recent<Kept>(ROOM) { it.picture.width * it.picture.height * BYTES }

/** @param isWhole there is no larger one to read */
private class Kept(val picture: ImageBitmap, private val isWhole: Boolean, val since: Instant = Clock.System.now()) {
    fun isEnough(place: IntSize): Boolean = isWhole || picture.width >= place.width && picture.height >= place.height
}

private fun isOld(since: Instant): Boolean = Clock.System.now() - since > CHANGES_IN

/** [picture] is null while it is on its way and, when [isOver], if it will never come. */
private class Search(val picture: ImageBitmap?, val isOver: Boolean = picture != null)

@Composable
actual fun Picture(source: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale, alignment: Alignment, colorFilter: ColorFilter?, placeholder: Painter?, error: Painter?, isChanging: Boolean) {
    val path = source.removePrefix(ASSETS)
    val place = remember { MutableStateFlow<IntSize?>(null) }
    val search by produceState(Search(pictures[path]?.picture), path) {
        // one from another path is not shown here
        value = Search(pictures[path]?.picture)
        var shown: Kept? = null
        var isFirst = true
        // the place grows when the phone is turned on its side: a larger picture is read, until then the small one stays
        place.filterNotNull().collect { size ->
            if (!isFirst && shown?.isEnough(size) != false) return@collect
            val kept = pictures[path] ?: shown
            shown = if (kept != null && kept.isEnough(size) && !(isFirst && isChanging && isOld(kept.since))) {
                kept
            } else {
                withContext(Dispatchers.IO) { if (':' in path) fromInternet(path, size, isChanging && isFirst) else readPicture(assetFile(path), size) }?.also { pictures[path] = it } ?: kept
            }
            isFirst = false
            value = Search(shown?.picture, isOver = true)
        }
    }
    val bitmap = search.picture
    val painter = if (bitmap != null) remember(bitmap) { smooth(bitmap) } else if (search.isOver) error else placeholder
    val measured = modifier.layout { measurable, constraints ->
        place.value = IntSize(if (constraints.hasBoundedWidth) constraints.maxWidth else 0, if (constraints.hasBoundedHeight) constraints.maxHeight else 0)
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    if (painter == null) Box(measured) else Image(painter, contentDescription, measured, alignment = alignment, contentScale = contentScale, colorFilter = colorFilter)
}

/** A small one may be drawn larger than it is: without it its edges are jagged. */
private fun smooth(bitmap: ImageBitmap): Painter = BitmapPainter(bitmap, filterQuality = FilterQuality.High)

private fun readPicture(file: Path, place: IntSize = IntSize.Zero): Kept? = try {
    decode(FileSystem.SYSTEM.read(file) { readByteArray() }, place)
} catch (_: IOException) {
    null
}

/** A picture larger than its place takes the memory and the time of every frame for nothing. */
private fun decode(bytes: ByteArray, place: IntSize): Kept? = try {
    val image = SkiaImage.makeFromEncoded(bytes)
    val whole = IntSize(image.width, image.height)
    val size = shrunk(whole, place)
    val bitmap = Bitmap()
    bitmap.allocPixels(ImageInfo.makeN32(size.width, size.height, ColorAlphaType.PREMUL))
    val to = Rect.makeWH(size.width.toFloat(), size.height.toFloat())
    Canvas(bitmap).drawImageRect(image, Rect.makeWH(whole.width.toFloat(), whole.height.toFloat()), to, FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR), paint = null, strict = true)
    bitmap.setImmutable()
    image.close()
    Kept(bitmap.asComposeImageBitmap(), isWhole = size == whole)
} catch (_: IllegalArgumentException) {
    null
}

@Composable
actual fun rememberRender(url: String): Render {
    val picture by produceState<ImageBitmap?>(null, url) {
        value = null
        value = withContext(Dispatchers.IO) { fromInternet(url) }?.picture
    }
    val bitmap = picture ?: return remember { Render(Nothing, isLoaded = false) }
    return remember(bitmap) { Render(smooth(bitmap), isLoaded = true) }
}

private object Nothing : Painter() {
    override val intrinsicSize = Size.Unspecified
    override fun DrawScope.onDraw() = Unit
}

/** It is kept on the phone, the next time the internet is not needed. An old one that changes is only for the time without it. */
private fun fromInternet(url: String, place: IntSize = IntSize.Zero, isChanging: Boolean = false): Kept? {
    val file = renderFile(url)
    if (isChanging && isOld(file)) return download(url, place) ?: readPicture(file, place)
    return readPicture(file, place) ?: download(url, place)
}

private fun isOld(file: Path): Boolean = FileSystem.SYSTEM.metadataOrNull(file)?.lastModifiedAtMillis?.let { isOld(Instant.fromEpochMilliseconds(it)) } ?: true

private fun renderFile(url: String): Path =
    (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String).toPath() / "renders" / url.substringAfter("://").replace('/', '_')

private fun download(url: String, place: IntSize): Kept? {
    val data = NSURL.URLWithString(url)?.let { NSData.dataWithContentsOfURL(it) } ?: return null
    val picture = decode(data.toByteArray(), place) ?: return null
    try {
        val file = renderFile(url)
        FileSystem.SYSTEM.createDirectories(checkNotNull(file.parent))
        // no space left: it is loaded again the next time
        data.writeToFile(file.toString(), atomically = true)
    } catch (_: IOException) {
        // the same
    }
    return picture
}

/** In one move: a picture is large. */
@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { array ->
    if (array.isNotEmpty()) array.usePinned { memcpy(it.addressOf(0), this@toByteArray.bytes, length) }
}

/** Of the pixels in the memory: about a hundred pictures of a list on an iPad. */
private const val ROOM = 96 * 1024 * 1024

/** Of a pixel. */
private const val BYTES = 4

/** Twitch draws the picture of a stream again about once in five minutes. */
private val CHANGES_IN = 5.minutes
