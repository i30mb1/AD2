package n7.ad2.feature.heroes.ui.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.core.ui.compose.view.SearchField
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.rememberMenuPadding
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val JUMP_INDEX = 30
private const val HERO_IMAGE_RATIO = 256f / 144f
private val MIN_TILE_WIDTH = 132.dp

/** The same shop window as the items: a title with the search, chips by attribute, portraits with the name on them. */
@Composable
internal fun HeroesScreen(
    heroes: List<VOHero>,
    query: String,
    onQueryChange: (query: String) -> Unit,
    onHeroClick: (hero: VOHero.Body) -> Unit,
    openPart: () -> Float,
) {
    val state = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    // null shows every attribute
    var picked by rememberSaveable { mutableStateOf<HeroAttribute?>(null) }
    val isTopScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val groups = remember(heroes) { heroGroups(heroes) }
    val shown = shownGroups(groups, picked)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed((maxWidth / MIN_TILE_WIDTH).toInt().coerceAtLeast(3)),
            state = state,
            contentPadding = rememberMenuPadding(openPart),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "top", span = { GridItemSpan(maxLineSpan) }, contentType = "top") {
                Top(
                    query = query,
                    onQueryChange = onQueryChange,
                    groups = groups,
                    picked = picked.takeIf { shown.singleOrNull()?.attribute == it },
                    onPick = { attribute ->
                        picked = attribute
                        scope.launch { state.scrollToItem(0) }
                    },
                )
            }
            shown.forEach { group ->
                item(key = "header_${group.attribute}", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    SectionTitle(stringResource(group.attribute.title), Modifier.padding(start = 8.dp, top = 10.dp, bottom = 2.dp), trailing = group.heroes.size.toString())
                }
                items(group.heroes, key = { "${group.attribute}_${it.name}" }, contentType = { "hero" }) { hero -> HeroCard(hero, onHeroClick) }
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
private fun Top(query: String, onQueryChange: (query: String) -> Unit, groups: List<HeroGroup>, picked: HeroAttribute?, onPick: (attribute: HeroAttribute?) -> Unit) {
    Column {
        Row(modifier = Modifier.padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(stringResource(Res.string.heroes_title), Modifier.padding(end = 12.dp))
            SearchField(query = query, onQueryChange = onQueryChange, hint = stringResource(Res.string.search_hero), modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(stringResource(Res.string.heroes_all), picked == null, onClick = { onPick(null) }, count = groups.sumOf { it.heroes.size })
            groups.forEach { group ->
                FilterChip(stringResource(group.attribute.title), picked == group.attribute, onClick = { onPick(group.attribute) }, count = group.heroes.size)
            }
        }
    }
}

private val HeroAttribute.title: StringResource
    get() = when (this) {
        HeroAttribute.STRENGTH -> Res.string.heroes_strength
        HeroAttribute.AGILITY -> Res.string.heroes_agility
        HeroAttribute.INTELLIGENCE -> Res.string.heroes_intelligence
        HeroAttribute.UNIVERSAL -> Res.string.heroes_universal
    }

@Composable
private fun HeroCard(hero: VOHero.Body, onHeroClick: (hero: VOHero.Body) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(HERO_IMAGE_RATIO)
            .clip(StyleKit.chipShape)
            .background(StyleKit.tile)
            .clickable(role = Role.Button) { onHeroClick(hero) },
    ) {
        Picture(
            modifier = Modifier.fillMaxSize(),
            source = hero.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = painterResource(Res.drawable.hero_placeholder),
        )
        Text(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            text = hero.name,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
