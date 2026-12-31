package n7.ad2.news.internal.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.core.ui.compose.view.rememberMenuPadding
import n7.ad2.news.api.NewsFilter
import n7.ad2.news.api.NewsPosts
import n7.ad2.news.internal.PatchCard
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.stringResource

private const val JUMP_INDEX = 20

/** Wider rows are a short text and an empty tail. */
private val WIDEST_LIST = 840.dp

/**
 * @param patch the newest one, null while it is not known
 * @param error stands in the place of the posts
 */
@Composable
internal fun NewsScreen(
    posts: NewsPosts,
    filter: NewsFilter,
    onFilter: (filter: NewsFilter) -> Unit,
    onPost: (id: String) -> Unit,
    openPart: () -> Float,
    patch: PatchCard? = null,
    onPatch: (version: String) -> Unit = {},
    error: (@Composable () -> Unit)? = null,
) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isFiltersScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val side = maxOf(12.dp, (maxWidth - WIDEST_LIST) / 2)
        // under a picture that takes more than a half of the screen its title is not seen
        val isBeside = (maxWidth - side * 2) / IMAGE_RATIO > maxHeight / 2
        LazyColumn(
            state = state,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = rememberMenuPadding(openPart, side),
        ) {
            item(key = "filters") {
                // the card is a part of the first item: it comes later than the posts and must not move them under a finger
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Filters(selected = filter, onSelect = { selected ->
                        onFilter(selected)
                        scope.launch { state.scrollToItem(0) }
                    })
                    if (patch != null) PatchCardItem(patch, onPatch)
                }
            }
            if (error != null) item(key = "error") { Box(Modifier.padding(top = 32.dp)) { error() } }
            items(posts.count) { index: Int ->
                val item = posts[index] ?: return@items
                if (index == 0) FeaturedNewsItem(item, isBeside, onPost) else NewsItem(item, onPost)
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
private fun Filters(selected: NewsFilter, onSelect: (NewsFilter) -> Unit) {
    Column {
        ScreenTitle(stringResource(Res.string.news_title), Modifier.padding(start = 2.dp, bottom = 10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(stringResource(Res.string.news_filter_all), selected == NewsFilter.ALL, onClick = { onSelect(NewsFilter.ALL) })
            FilterChip(stringResource(Res.string.news_filter_official), selected == NewsFilter.OFFICIAL, onClick = { onSelect(NewsFilter.OFFICIAL) })
            FilterChip(stringResource(Res.string.news_filter_press), selected == NewsFilter.PRESS, onClick = { onSelect(NewsFilter.PRESS) })
        }
    }
}
