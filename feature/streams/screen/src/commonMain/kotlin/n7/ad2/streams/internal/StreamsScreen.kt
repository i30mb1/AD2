package n7.ad2.streams.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.LoadingAnimation
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.core.ui.compose.view.rememberMenuPadding
import n7.ad2.streams.internal.common.rememberNowMillis
import n7.ad2.streams.internal.common.uptimeText
import n7.ad2.streams.internal.common.viewersText
import n7.ad2.streams.internal.model.StreamsLanguage
import n7.ad2.streams.internal.model.VOStream
import n7.ad2.streams.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val JUMP_INDEX = 20
private const val IMAGE_RATIO = 16f / 9f

/** Wider rows are a short text and an empty tail. */
private val WIDEST_LIST = 840.dp
private val scrimColor = Color.Black.copy(alpha = 0.65f)
private val tagBorderColor = Color(0xFF3A3D43)

/** That many streams before the end the next ones are asked for. */
private const val NEAR_END = 33

@Composable
internal fun StreamsScreen(
    streams: StreamsViewModel.State,
    language: StreamsLanguage,
    onLanguageSelected: (StreamsLanguage) -> Unit,
    onStreamClicked: (login: String) -> Unit,
    onEndNear: () -> Unit,
    onRetry: () -> Unit,
    openPart: () -> Float,
) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isFiltersScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val count = streams.streams.size
    val isEndNear by remember(count) { derivedStateOf { (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) > count - NEAR_END } }
    val now = rememberNowMillis()

    LaunchedEffect(streams, isEndNear) { if (isEndNear) onEndNear() }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val side = maxOf(12.dp, (maxWidth - WIDEST_LIST) / 2)
        // under a picture that takes more than a half of the screen the name is not seen
        val isBeside = (maxWidth - side * 2) / IMAGE_RATIO > maxHeight / 2
        LazyColumn(
            state = state,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = rememberMenuPadding(openPart, side),
        ) {
            item(key = "filters") {
                Filters(selected = language, onSelect = { selected ->
                    onLanguageSelected(selected)
                    scope.launch { state.scrollToItem(0) }
                })
            }
            when {
                streams.isLoading && count == 0 -> item(key = "loading") {
                    Box(Modifier.fillParentMaxSize(0.8f), contentAlignment = Alignment.Center) { LoadingAnimation() }
                }

                streams.error != null -> item(key = "error") {
                    Box(Modifier.fillParentMaxSize(0.8f)) { ErrorScreen(streams.error, onRetry) }
                }

                else -> items(count) { index: Int ->
                    val stream = streams.streams[index]
                    if (index == 0) TopStream(stream, now, isBeside, onStreamClicked) else StreamItem(stream, now, onStreamClicked)
                }
            }
            if (streams.isLoadingMore) {
                item(key = "append") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingAnimation() }
                }
            }
        }
        StatusBarScrim({ state.canScrollBackward }, openPart)
        ScrollToTopFab(
            isVisible = isFiltersScrolledAway,
            onClick = {
                scope.launch {
                    if (state.firstVisibleItemIndex > JUMP_INDEX) state.scrollToItem(JUMP_INDEX)
                    state.animateScrollToItem(0)
                }
            },
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun Filters(selected: StreamsLanguage, onSelect: (StreamsLanguage) -> Unit) {
    Column {
        ScreenTitle(stringResource(Res.string.streams_title), Modifier.padding(start = 2.dp, bottom = 10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(stringResource(Res.string.streams_filter_all), selected == StreamsLanguage.ALL, onClick = { onSelect(StreamsLanguage.ALL) })
            FilterChip(stringResource(Res.string.streams_filter_russian), selected == StreamsLanguage.RUSSIAN, onClick = { onSelect(StreamsLanguage.RUSSIAN) })
            FilterChip(stringResource(Res.string.streams_filter_english), selected == StreamsLanguage.ENGLISH, onClick = { onSelect(StreamsLanguage.ENGLISH) })
        }
    }
}

/** The most watched stream: wide picture with the badges on it, the name and the title under it or, on a low screen, [isBeside] it. */
@Composable
private fun TopStream(stream: VOStream, now: Long, isBeside: Boolean, onStreamClicked: (login: String) -> Unit) {
    val card = Modifier
        .fillMaxWidth()
        .clip(AppTheme.shape.medium)
        .background(AppTheme.color.surface)
        .clickable { onStreamClicked(stream.streamerName) }
    if (isBeside) {
        Row(card, verticalAlignment = Alignment.CenterVertically) {
            TopPicture(stream, now, Modifier.weight(1f))
            TopText(stream, Modifier.weight(1f))
        }
    } else {
        Column(card) {
            TopPicture(stream, now, Modifier.fillMaxWidth())
            TopText(stream)
        }
    }
}

@Composable
private fun TopPicture(stream: VOStream, now: Long, modifier: Modifier) {
    Box(modifier.aspectRatio(IMAGE_RATIO)) {
        Thumbnail(stream.largeImageUrl, Modifier.fillMaxSize())
        LiveBadge(Modifier.padding(8.dp).align(Alignment.TopStart))
        ViewersBadge(stream.viewers, Modifier.padding(8.dp).align(Alignment.BottomStart))
        val uptime = uptimeText(stream.startedAtMillis, now)
        if (uptime.isNotEmpty()) {
            Text(
                text = uptime,
                style = AppTheme.style.body,
                color = Color.White,
                modifier = Modifier
                    .padding(8.dp)
                    .align(Alignment.BottomEnd)
                    .clip(AppTheme.shape.small)
                    .background(scrimColor)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun TopText(stream: VOStream, modifier: Modifier = Modifier) {
    Column(modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = stream.displayName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor)
            LanguageTag(stream.language, Modifier.padding(start = 8.dp))
        }
        Text(
            text = stream.title,
            style = AppTheme.style.H5,
            color = AppTheme.color.textSecondaryColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Every other stream: small picture on the left, name, title and how long it is live. */
@Composable
private fun StreamItem(stream: VOStream, now: Long, onStreamClicked: (login: String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shape.medium)
            .background(AppTheme.color.surface)
            .clickable { onStreamClicked(stream.streamerName) }
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(128.dp)
                .aspectRatio(IMAGE_RATIO)
                .clip(AppTheme.shape.small),
        ) {
            Thumbnail(stream.imageUrl, Modifier.fillMaxSize())
            ViewersBadge(stream.viewers, Modifier.padding(4.dp).align(Alignment.BottomStart))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stream.displayName,
                    style = AppTheme.style.H5,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.color.textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                LanguageTag(stream.language, Modifier.padding(start = 6.dp))
            }
            Text(
                text = stream.title,
                style = AppTheme.style.body,
                color = AppTheme.color.textSecondaryColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            val uptime = uptimeText(stream.startedAtMillis, now)
            if (uptime.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.streams_on_air, uptime),
                    fontSize = 11.sp,
                    lineHeight = 1.2.em,
                    color = AppTheme.color.textSecondaryColor.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun Thumbnail(url: String, modifier: Modifier) {
    Picture(
        source = url,
        isChanging = true,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = painterResource(Res.drawable.stream_placeholder),
        modifier = modifier.background(AppTheme.color.background),
    )
}

@Composable
internal fun LiveBadge(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.streams_live),
        style = AppTheme.style.body,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = Color.White,
        modifier = modifier
            .clip(AppTheme.shape.small)
            .background(AppTheme.color.primary)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun ViewersBadge(viewers: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(AppTheme.shape.small)
            .background(scrimColor)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(AppTheme.color.primary),
        )
        Text(
            text = viewersText(viewers),
            style = AppTheme.style.body,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun LanguageTag(language: String, modifier: Modifier = Modifier) {
    if (language.isEmpty()) return
    Text(
        text = language.uppercase(),
        fontSize = 9.sp,
        lineHeight = 1.2.em,
        fontWeight = FontWeight.Bold,
        color = AppTheme.color.textSecondaryColor,
        modifier = modifier
            .border(1.dp, tagBorderColor, AppTheme.shape.small)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}
