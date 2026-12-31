package n7.ad2.news.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.news.api.NewsVO
import n7.ad2.news.internal.PatchCard
import n7.ad2.news.internal.pictureAddress
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal const val IMAGE_RATIO = 16f / 9f
private val pressColor = Color(0xFF64B5F6)
internal val pressBadgeColor = Color(0xFF3A5A80)

/** The newest post: big picture and the whole title, [isBeside] it when the screen is low. */
@Composable
internal fun FeaturedNewsItem(item: NewsVO, isBeside: Boolean, onPost: (id: String) -> Unit, modifier: Modifier = Modifier) {
    val card = modifier
        .fillMaxWidth()
        .clip(AppTheme.shape.medium)
        .background(AppTheme.color.surface)
        .clickable { onPost(item.id) }
    if (isBeside) {
        Row(card, verticalAlignment = Alignment.CenterVertically) {
            PostPicture(item, Modifier.weight(1f))
            FeaturedText(item, Modifier.weight(1f))
        }
    } else {
        Column(card) {
            PostPicture(item, Modifier.fillMaxWidth())
            FeaturedText(item)
        }
    }
}

@Composable
private fun FeaturedText(item: NewsVO, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceBadge(item)
            if (item.date.isNotEmpty()) {
                Text(
                    text = item.date.uppercase(),
                    style = AppTheme.style.body,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.color.textSecondaryColor,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        Text(text = item.title, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor)
    }
}

@Composable
private fun PostPicture(item: NewsVO, modifier: Modifier) {
    val placeholder = painterResource(Res.drawable.news_placeholder)
    Picture(
        source = pictureAddress(item.imageUrl),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = placeholder,
        error = placeholder,
        modifier = modifier
            .aspectRatio(IMAGE_RATIO)
            .background(AppTheme.color.background),
    )
}

/** Every other post: small picture on the left, up to three lines of title and where it came from. */
@Composable
internal fun NewsItem(item: NewsVO, onPost: (id: String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppTheme.shape.medium)
            .background(AppTheme.color.surface)
            .clickable { onPost(item.id) }
            .padding(8.dp),
    ) {
        PostPicture(item, Modifier.width(112.dp).clip(AppTheme.shape.small))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
                .heightIn(min = 63.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = item.title,
                style = AppTheme.style.H5,
                fontWeight = FontWeight.Medium,
                color = AppTheme.color.textColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (item.isOfficial) AppTheme.color.primary else pressColor),
                )
                Text(
                    text = if (item.date.isEmpty()) item.source else "${item.source} · ${item.date}",
                    style = AppTheme.style.body,
                    color = AppTheme.color.textSecondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/** The newest patch: when it came out and how much it has touched. */
@Composable
internal fun PatchCardItem(patch: PatchCard, onPatch: (version: String) -> Unit) {
    val heroes = if (patch.heroes > 0) pluralStringResource(Res.plurals.news_patch_heroes_count, patch.heroes, patch.heroes) else null
    val items = if (patch.items > 0) pluralStringResource(Res.plurals.news_patch_items_count, patch.items, patch.items) else null
    val touched = listOfNotNull(heroes, items).joinToString()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shape.medium)
            .background(AppTheme.color.surface)
            .clickable(role = Role.Button) { onPatch(patch.version) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = stringResource(Res.string.news_patch, patch.version), fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor)
            Text(
                text = listOf(patch.date, touched).filter { it.isNotEmpty() }.joinToString(" · "),
                style = AppTheme.style.body,
                lineHeight = 17.sp,
                color = AppTheme.color.textSecondaryColor,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppTheme.color.primary, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SourceBadge(item: NewsVO) {
    if (item.source.isEmpty()) return
    Text(
        text = item.source.uppercase(),
        style = AppTheme.style.body,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = Modifier
            .clip(AppTheme.shape.small)
            .background(if (item.isOfficial) AppTheme.color.primary else pressBadgeColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
