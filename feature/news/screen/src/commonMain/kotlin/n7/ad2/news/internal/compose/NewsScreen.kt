package n7.ad2.news.internal.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.news.api.NewsFilter
import n7.ad2.news.api.NewsPosts
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.stringResource

private const val JUMP_INDEX = 20

@Composable
internal fun NewsScreen(posts: NewsPosts, filter: NewsFilter, onFilter: (filter: NewsFilter) -> Unit, onPost: (id: String) -> Unit, openPart: () -> Float) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val padding = remember(insetsTop, insetsBottom, openPart) { MenuPadding(insetsTop, insetsBottom, openPart) }
    val isFiltersScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = padding,
        ) {
            item(key = "filters") {
                Filters(selected = filter, onSelect = { selected ->
                    onFilter(selected)
                    scope.launch { state.scrollToItem(0) }
                })
            }
            items(posts.count) { index: Int ->
                val item = posts[index] ?: return@items
                if (index == 0) FeaturedNewsItem(item, onPost) else NewsItem(item, onPost)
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
private fun Filters(selected: NewsFilter, onSelect: (NewsFilter) -> Unit) {
    Column {
        ScreenTitle(stringResource(Res.string.news_title), Modifier.padding(start = 2.dp, bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(stringResource(Res.string.news_filter_all), selected == NewsFilter.ALL, onClick = { onSelect(NewsFilter.ALL) })
            FilterChip(stringResource(Res.string.news_filter_official), selected == NewsFilter.OFFICIAL, onClick = { onSelect(NewsFilter.OFFICIAL) })
            FilterChip(stringResource(Res.string.news_filter_press), selected == NewsFilter.PRESS, onClick = { onSelect(NewsFilter.PRESS) })
        }
    }
}
