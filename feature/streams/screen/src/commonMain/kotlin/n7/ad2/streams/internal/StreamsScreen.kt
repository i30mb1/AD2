package n7.ad2.streams.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.LoadingAnimation
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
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
    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val padding = remember(insetsTop, insetsBottom, openPart) { MenuPadding(insetsTop, insetsBottom, openPart) }
    val isFiltersScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val count = streams.streams.size
    val isEndNear by remember(count) { derivedStateOf { (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) > count - NEAR_END } }
    val now = rememberNowMillis()

    LaunchedEffect(streams, isEndNear) { if (isEndNear) onEndNear() }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = padding,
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
                    if (index == 0) TopStream(stream, now, onStreamClicked) else StreamItem(stream, now, onStreamClicked)
                }
            }
            if (streams.isLoadingMore) {
                item(key = "append") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingAnimation() }
                }
            }
        }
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

/** Room for the bars of the phone, as much of it as the menu has opened. It is read while the list is laid out: a moving menu builds nothing anew. */
@Stable
private class MenuPadding(private val insetsTop: Dp, private val insetsBottom: Dp, private val openPart: () -> Float) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = 12.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = 12.dp
    override fun calculateTopPadding() = 6.dp + insetsTop * openPart()
    override fun calculateBottomPadding() = 16.dp + insetsBottom * openPart()
}

@Composable
private fun Filters(selected: StreamsLanguage, onSelect: (StreamsLanguage) -> Unit) {
    Column {
        ScreenTitle(stringResource(Res.string.streams_title), Modifier.padding(start = 2.dp, bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(stringResource(Res.string.streams_filter_all), selected == StreamsLanguage.ALL, onClick = { onSelect(StreamsLanguage.ALL) })
            FilterChip(stringResource(Res.string.streams_filter_russian), selected == StreamsLanguage.RUSSIAN, onClick = { onSelect(StreamsLanguage.RUSSIAN) })
            FilterChip(stringResource(Res.string.streams_filter_english), selected == StreamsLanguage.ENGLISH, onClick = { onSelect(StreamsLanguage.ENGLISH) })
        }
    }
}

/** The most watched stream: wide picture with the badges on it, the name and the title under it. */
@Composable
private fun TopStream(stream: VOStream, now: Long, onStreamClicked: (login: String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shape.medium)
            .background(AppTheme.color.surface)
            .clickable { onStreamClicked(stream.streamerName) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(IMAGE_RATIO),
        ) {
            Thumbnail(stream, Modifier.fillMaxSize())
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
        Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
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
            Thumbnail(stream, Modifier.fillMaxSize())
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
                    color = AppTheme.color.textSecondaryColor.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun Thumbnail(stream: VOStream, modifier: Modifier) {
    Picture(
        source = stream.imageUrl,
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
        fontWeight = FontWeight.Bold,
        color = AppTheme.color.textSecondaryColor,
        modifier = modifier
            .border(1.dp, tagBorderColor, AppTheme.shape.small)
            .padding(horizontal = 4.dp),
    )
}
