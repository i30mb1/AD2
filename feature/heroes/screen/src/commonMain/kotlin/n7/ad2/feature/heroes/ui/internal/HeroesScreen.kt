package n7.ad2.feature.heroes.ui.internal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.LinkLine
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.SearchField
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.core.ui.compose.view.rememberMenuPadding
import n7.ad2.core.ui.compose.view.toScreenEdges
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.resources.*
import org.jetbrains.compose.resources.stringResource

private const val JUMP_INDEX = 30

/** The same shop window as the items: a title with the search, chips by attribute, portraits with the name on them. */
@Composable
internal fun HeroesScreen(
    heroes: List<VOHero>,
    query: String,
    onQueryChange: (query: String) -> Unit,
    onHeroClick: (hero: VOHero.Body) -> Unit,
    onDraft: () -> Unit,
    openPart: () -> Float,
) {
    val state = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    // null shows every attribute
    var picked by rememberSaveable { mutableStateOf<HeroAttribute?>(null) }
    val isTopScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val groups = remember(heroes) { heroGroups(heroes) }
    val shown = shownGroups(groups, picked)

    Box(modifier = Modifier.fillMaxSize()) {
        HeroGrid(shown, state, rememberMenuPadding(openPart, side = LIST_SIDE), onHeroClick) {
            item(key = "top", span = { GridItemSpan(maxLineSpan) }, contentType = "top") {
                Top(
                    query = query,
                    onQueryChange = onQueryChange,
                    onDraft = onDraft,
                    groups = groups,
                    picked = picked.takeIf { shown.singleOrNull()?.attribute == it },
                    onPick = { attribute ->
                        picked = attribute
                        scope.launch { state.scrollToItem(0) }
                    },
                )
            }
        }
        StatusBarScrim({ state.canScrollBackward }, openPart)
        ScrollToTopFab(
            isVisible = isTopScrolledAway,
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
private fun Top(query: String, onQueryChange: (query: String) -> Unit, onDraft: () -> Unit, groups: List<HeroGroup>, picked: HeroAttribute?, onPick: (attribute: HeroAttribute?) -> Unit) {
    Column {
        Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(stringResource(Res.string.heroes_title), Modifier.padding(end = 12.dp))
            SearchField(query = query, onQueryChange = onQueryChange, hint = stringResource(Res.string.search_hero), modifier = Modifier.weight(1f))
        }
        LinkLine(stringResource(Res.string.draft_open), onDraft, Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp))
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .toScreenEdges(LIST_SIDE)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(stringResource(Res.string.heroes_all), picked == null, onClick = { onPick(null) }, count = groups.sumOf { it.heroes.size })
            groups.forEach { group ->
                FilterChip(stringResource(group.attribute.title), picked == group.attribute, onClick = { onPick(group.attribute) }, count = group.heroes.size)
            }
        }
    }
}
