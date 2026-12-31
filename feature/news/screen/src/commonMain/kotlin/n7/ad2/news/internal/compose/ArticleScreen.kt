package n7.ad2.news.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.LoadingAnimation
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.items.domain.model.ArticleBlock
import n7.ad2.items.domain.model.ArticleText
import n7.ad2.news.internal.ArticleViewModel
import n7.ad2.news.internal.pictureAddress
import n7.ad2.news.internal.rememberShare
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val bodyColor = Color(0xFFE3E5E8)
private val linkColor = Color(0xFFFF6E62)

/** The eyes lose the beginning of the next line when the lines are longer. */
private val WIDEST_TEXT = 720.dp

/** Consecutive list items are drawn as one card, so the screen works with these instead of raw blocks. */
private sealed interface ArticlePart {
    data class Single(val block: ArticleBlock) : ArticlePart
    data class BulletList(val items: List<ArticleBlock.ListItem>) : ArticlePart
}

@Composable
internal fun ArticleScreen(state: ArticleViewModel.State, onBack: () -> Unit, onRetry: () -> Unit) {
    val header = state.header
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // the feed already shows the first picture of the post on top, it isn't repeated in the text
    val parts = state.blocks
        .filterIndexed { index, block -> !(index == 0 && block is ArticleBlock.Image && block.url == header?.imageUrl) }
        .toParts()

    val listState = rememberLazyListState()
    val clock = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // only the picture goes under the camera of a lying phone
        val besideCamera = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        val besideText = besideCamera.padding(horizontal = maxOf(16.dp, (maxWidth - WindowInsets.safeDrawing.width() - WIDEST_TEXT) / 2))
        // the title is seen under the picture on a screen that lies on its side too
        val imageHeight = minOf(maxWidth / IMAGE_RATIO, maxHeight / 2)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomInset + 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") { HeaderImage(header, onBack, imageHeight, besideCamera) }
            if (header != null) {
                item(key = "meta") { Meta(header, besideText) }
                item(key = "title") {
                    Text(
                        text = header.title,
                        fontSize = 26.sp,
                        lineHeight = 31.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppTheme.color.textColor,
                        modifier = besideText,
                    )
                }
            }
            when {
                state.isLoading -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingAnimation() }
                }
                state.isError -> item(key = "error") { ErrorBlock(stringResource(Res.string.news_article_error), onRetry) }
                else -> parts.forEachIndexed { index, part ->
                    item(key = "part-$index") { ArticlePartView(part, besideText) }
                }
            }
            if (header != null && header.url.isNotEmpty() && !state.isLoading) {
                item(key = "original") { OpenOriginalButton(header.url, besideText) }
            }
        }
        // the picture is under the clock on purpose, the text after it is not
        StatusBarScrim({ listState.layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.index > 0 || it.offset + it.size < clock * 2 } == true })
    }
}

@Composable
private fun WindowInsets.width(): Dp {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return with(density) { (getLeft(this, direction) + getRight(this, direction)).toDp() }
}

@Composable
private fun HeaderImage(header: ArticleViewModel.Header?, onBack: () -> Unit, height: Dp, besideCamera: Modifier) {
    val shareTitle = stringResource(Res.string.news_share)
    val share = rememberShare(shareTitle)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(AppTheme.color.surface),
    ) {
        if (header != null) {
            val placeholder = painterResource(Res.drawable.news_placeholder)
            Picture(
                source = pictureAddress(header.imageUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = placeholder,
                error = placeholder,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        // the clock is white and so are many pictures
                        0f to AppTheme.color.background.copy(alpha = 0.8f),
                        0.15f to AppTheme.color.background.copy(alpha = 0.55f),
                        0.35f to Color.Transparent,
                        0.7f to Color.Transparent,
                        1f to AppTheme.color.background,
                    ),
                ),
        )
        Row(
            modifier = besideCamera
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RoundButton(Icons.Default.KeyboardArrowLeft, stringResource(Res.string.news_back), onBack)
            if (header != null && header.url.isNotEmpty()) {
                RoundButton(Icons.Default.Share, shareTitle) { share(header.title, "${header.title}\n${header.url}") }
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f)),
    ) {
        Icon(imageVector = icon, contentDescription = description, tint = Color.White)
    }
}

@Composable
private fun Meta(header: ArticleViewModel.Header, modifier: Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (header.source.isNotEmpty()) {
            Text(
                text = header.source.uppercase(),
                style = AppTheme.style.body,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .clip(AppTheme.shape.small)
                    .background(if (header.isOfficial) AppTheme.color.primary else pressBadgeColor)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        val details = listOf(header.date, header.author).filter { it.isNotEmpty() }.joinToString(" · ")
        if (details.isNotEmpty()) {
            Text(
                text = details,
                style = AppTheme.style.body,
                color = AppTheme.color.textSecondaryColor,
            )
        }
    }
}

@Composable
private fun ArticlePartView(part: ArticlePart, modifier: Modifier) {
    when (part) {
        is ArticlePart.BulletList -> Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(AppTheme.shape.medium)
                .background(AppTheme.color.surface)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            part.items.forEach { item ->
                Row {
                    Box(
                        Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(AppTheme.shape.small)
                            .background(AppTheme.color.primary),
                    )
                    Text(
                        text = item.text.toAnnotatedString(),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = bodyColor,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        }
        is ArticlePart.Single -> when (val block = part.block) {
            is ArticleBlock.Heading -> Text(
                text = block.text.toAnnotatedString(),
                fontSize = 19.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = AppTheme.color.textColor,
                modifier = modifier.padding(top = 6.dp),
            )
            is ArticleBlock.Paragraph -> Text(
                text = block.text.toAnnotatedString(),
                fontSize = 15.sp,
                lineHeight = 23.sp,
                color = bodyColor,
                modifier = modifier,
            )
            is ArticleBlock.Quote -> Text(
                text = block.text.toAnnotatedString(),
                fontSize = 15.sp,
                lineHeight = 23.sp,
                color = bodyColor,
                modifier = modifier
                    .fillMaxWidth()
                    .clip(AppTheme.shape.medium)
                    .background(AppTheme.color.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
            is ArticleBlock.Image -> Picture(
                source = pictureAddress(block.url),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = modifier
                    .fillMaxWidth()
                    .clip(AppTheme.shape.medium),
            )
            is ArticleBlock.ListItem -> Unit
        }
    }
}

@Composable
internal fun OpenOriginalButton(url: String, modifier: Modifier) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(AppTheme.shape.medium)
            .border(1.dp, AppTheme.color.primary, AppTheme.shape.medium)
            .clickable(role = Role.Button) { uriHandler.openUri(url) },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.news_open_original).uppercase(),
            style = AppTheme.style.H5,
            fontWeight = FontWeight.Bold,
            color = AppTheme.color.textColor,
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = AppTheme.color.primary,
            modifier = Modifier
                .padding(start = 4.dp)
                .size(20.dp),
        )
    }
}

@Composable
internal fun ErrorBlock(text: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = text, style = AppTheme.style.H5, color = AppTheme.color.textSecondaryColor)
        Text(
            text = stringResource(Res.string.news_retry).uppercase(),
            style = AppTheme.style.H5,
            fontWeight = FontWeight.Bold,
            color = AppTheme.color.primary,
            modifier = Modifier
                .clip(AppTheme.shape.medium)
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

private fun List<ArticleBlock>.toParts(): List<ArticlePart> {
    val result = mutableListOf<ArticlePart>()
    val list = mutableListOf<ArticleBlock.ListItem>()
    fun flushList() {
        if (list.isNotEmpty()) result.add(ArticlePart.BulletList(list.toList()))
        list.clear()
    }
    forEach { block ->
        if (block is ArticleBlock.ListItem) {
            list.add(block)
        } else {
            flushList()
            result.add(ArticlePart.Single(block))
        }
    }
    flushList()
    return result
}

private fun List<ArticleText>.toAnnotatedString(): AnnotatedString = buildAnnotatedString {
    forEach { part ->
        val style = SpanStyle(
            fontWeight = if (part.isBold) FontWeight.Bold else null,
            fontStyle = if (part.isItalic) FontStyle.Italic else null,
        )
        val link = part.link
        if (link != null) {
            withLink(LinkAnnotation.Url(link, TextLinkStyles(style.copy(color = linkColor, textDecoration = TextDecoration.Underline)))) { append(part.text) }
        } else {
            withStyle(style) { append(part.text) }
        }
    }
}
