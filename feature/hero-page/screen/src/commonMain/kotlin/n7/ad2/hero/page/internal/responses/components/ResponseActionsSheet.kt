package n7.ad2.hero.page.internal.responses.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private val savedColor = Color(0xFF81C784)

/** What can be done with one response: listen, keep it on the phone, and what else the phone is good for. */
@Composable
internal fun ResponseActionsSheet(
    item: HeroResponse,
    category: String,
    isPlaying: Boolean,
    progress: () -> Float,
    isSaving: Boolean,
    onPlayClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: (() -> Unit)?,
    moreActions: @Composable (response: HeroResponse) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(AppTheme.color.textSecondaryColor.copy(alpha = 0.3f)),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayButton(isPlaying = isPlaying, onClick = onPlayClick, size = 52)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(text = item.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor)
                Text(text = "${item.heroName} · $category", style = AppTheme.style.body, color = AppTheme.color.textSecondaryColor)
                PlayedPart(progress = { if (isPlaying) progress() else 0f }, background = AppTheme.color.background)
            }
        }

        val saveTitle = when {
            item.isSaved -> Res.string.response_downloaded
            isSaving -> Res.string.response_downloading
            else -> Res.string.response_download
        }
        ActionRow(
            icon = vectorResource(Res.drawable.download),
            iconTint = if (item.isSaved) savedColor else AppTheme.color.textColor,
            title = stringResource(saveTitle),
            hint = stringResource(Res.string.response_download_hint),
            isEnabled = !item.isSaved && !isSaving,
            onClick = onSaveClick,
        ) {
            when {
                item.isSaved -> Icon(Icons.Default.CheckCircle, contentDescription = null, tint = savedColor)
                isSaving -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AppTheme.color.primary)
            }
        }
        if (onShareClick != null) {
            ActionRow(
                icon = Icons.Default.Share,
                iconTint = AppTheme.color.textColor,
                title = stringResource(Res.string.response_share),
                hint = stringResource(Res.string.response_share_hint),
                isEnabled = !isSaving,
                onClick = onShareClick,
            )
        }
        moreActions(item)
    }
}

@Composable
private fun ActionRow(icon: ImageVector, iconTint: Color, title: String, hint: String, isEnabled: Boolean, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(StyleKit.tileShape)
            .background(AppTheme.color.background)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            Text(text = title, style = AppTheme.style.H5, fontWeight = FontWeight.Medium, color = AppTheme.color.textColor)
            Text(text = hint, style = AppTheme.style.body, color = AppTheme.color.textSecondaryColor)
        }
        trailing()
    }
}
