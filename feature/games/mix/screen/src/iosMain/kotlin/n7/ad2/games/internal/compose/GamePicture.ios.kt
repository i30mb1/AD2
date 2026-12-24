package n7.ad2.games.internal.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import n7.ad2.core.ui.Picture

/** The files of the app are read fast: they need no fade. */
@Composable
internal actual fun GamePicture(source: String?, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) =
    if (source.isNullOrEmpty()) Box(modifier) else Picture(source, contentDescription, modifier, contentScale)
