package n7.ad2.hero.page.internal.responses.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private val arcanaColor = Color(0xFFD8AF54)

/** Play button, the line itself with a progress bar while it plays, and the "more" button for the other actions. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ResponseBodyItem(
    item: HeroResponse,
    isPlaying: Boolean,
    progress: () -> Float,
    canShare: Boolean,
    onPlayClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .combinedClickable(onClick = onPlayClick, onLongClick = onMoreClick)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayButton(isPlaying = isPlaying, onClick = onPlayClick)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = item.title,
                fontSize = 15.sp,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                color = AppTheme.color.textColor,
            )
            if (isPlaying) PlayedPart(progress, background = Color.White.copy(alpha = 0.12f))
        }
        if (item.isArcane) {
            // the same line in the voice of an arcana or persona, right under the usual one
            Icon(
                painter = painterResource(Res.drawable.arcana),
                contentDescription = stringResource(Res.string.response_arcana),
                tint = arcanaColor,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(18.dp),
            )
        }
        if (item.icons.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(start = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item.icons.forEach { icon ->
                    Picture(
                        source = icon,
                        // the folder is named after the hero or the item
                        contentDescription = icon.substringBeforeLast("/").substringAfterLast("/"),
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape),
                    )
                }
            }
        }
        if (item.isSaved) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = stringResource(Res.string.response_downloaded),
                tint = Color(0xFF81C784),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(16.dp),
            )
        }
        IconButton(onClick = onMoreClick) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(if (canShare) Res.string.response_actions_share else Res.string.response_actions),
                tint = AppTheme.color.textSecondaryColor,
            )
        }
    }
}

/** A tile like the other buttons of the app: dark with a red triangle, filled red while the line plays. */
@Composable
internal fun PlayButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Int = 40) {
    TileButton(
        icon = if (isPlaying) vectorResource(Res.drawable.pause) else Icons.Default.PlayArrow,
        contentDescription = stringResource(if (isPlaying) Res.string.response_pause else Res.string.response_play),
        onClick = onClick,
        modifier = modifier,
        size = size.dp,
        isFilled = isPlaying,
        background = AppTheme.color.surface,
        tint = AppTheme.color.primary,
    )
}

@Composable
internal fun PlayedPart(progress: () -> Float, background: Color) {
    LinearProgressIndicator(
        progress = progress(),
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape),
        color = AppTheme.color.primary,
        backgroundColor = background,
    )
}
