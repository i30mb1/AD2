package n7.ad2.games.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/**
 * A picture fades in once it is loaded instead of popping up; one already in memory comes at once.
 *
 * @param source the address of a file that comes with the app, null leaves the place empty
 */
@Composable
internal expect fun GamePicture(source: String?, contentDescription: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit)
