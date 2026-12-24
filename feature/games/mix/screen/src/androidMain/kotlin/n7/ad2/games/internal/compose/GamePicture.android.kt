package n7.ad2.games.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
internal actual fun GamePicture(source: String?, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    val context = LocalContext.current
    val request = remember(source) { ImageRequest.Builder(context).data(source).crossfade(true).build() }
    AsyncImage(request, contentDescription, modifier, contentScale = contentScale)
}
