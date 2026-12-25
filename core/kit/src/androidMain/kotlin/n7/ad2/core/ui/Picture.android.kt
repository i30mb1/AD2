package n7.ad2.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Size

@Composable
actual fun Picture(source: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale, alignment: Alignment, colorFilter: ColorFilter?, placeholder: Painter?, error: Painter?, isChanging: Boolean) =
    AsyncImage(if (':' in source) source else ASSETS + source, contentDescription, modifier, placeholder, error, alignment = alignment, contentScale = contentScale, colorFilter = colorFilter)

@Composable
actual fun rememberRender(url: String): Render {
    val context = LocalContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(url).size(Size.ORIGINAL).build() }
    val painter = rememberAsyncImagePainter(request)
    return Render(painter, isLoaded = painter.state is AsyncImagePainter.State.Success)
}
