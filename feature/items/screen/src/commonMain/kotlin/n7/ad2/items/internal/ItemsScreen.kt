package n7.ad2.items.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.LocalTextStyle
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.SearchField
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.WholeWords
import n7.ad2.core.ui.compose.view.rememberMenuPadding
import n7.ad2.core.ui.compose.view.toScreenEdges
import n7.ad2.core.ui.goldText
import n7.ad2.items.internal.model.ItemUI
import n7.ad2.items.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val JUMP_INDEX = 20
private const val ITEM_IMAGE_RATIO = 88f / 64f
private val MIN_TILE_WIDTH = 132.dp
private val GAP = 6.dp
private val LIST_SIDE = 4.dp

/** "Appearance" is whole on such a tile with letters of the usual size. */
private val NARROWEST_TILE = 82.dp

private class Section(val title: String, val items: List<ItemUI.Body>)

/**
 * A shop window: large pictures with the name and the price on them, three in a row on a phone and more on a wide
 * screen. The chips on top leave one section on the screen.
 */
@Composable
internal fun ItemsScreen(
    items: List<ItemUI>,
    query: String,
    onQueryChange: (query: String) -> Unit,
    onItemClick: (item: ItemUI.Body) -> Unit,
    openPart: () -> Float,
) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // title of the only section shown, null shows all of them
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val isTopScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val sections = remember(items) { sectionsOf(items) }
    // a search may leave nothing of the picked section: then every section is shown again
    val shown = sections.filter { it.title == picked }.ifEmpty { sections }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val perRow = (maxWidth / MIN_TILE_WIDTH).toInt().coerceAtLeast(3)
        val narrowTile = (maxWidth - LIST_SIDE * 2 - GAP * perRow) / (perRow + 1)
        // on a wide screen most sections would keep a short row anyway, and the tiles of the others would be of another size
        val fontScale = LocalDensity.current.fontScale
        val canWiden = perRow == 3 && narrowTile >= NARROWEST_TILE * fontScale
        val tile = (maxWidth - LIST_SIDE * 2 - GAP * (perRow - 1)) / perRow
        // the largest letters of Android do not grow over what a tile can hold
        val textScale = minOf(1f, tile / (NARROWEST_TILE * fontScale))
        LazyColumn(
            state = state,
            contentPadding = rememberMenuPadding(openPart, side = LIST_SIDE),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            item(key = "top", contentType = "top") {
                Top(
                    query = query,
                    onQueryChange = onQueryChange,
                    sections = sections,
                    picked = picked.takeIf { shown.singleOrNull()?.title == it },
                    onPick = { title ->
                        picked = title
                        scope.launch { state.scrollToItem(0) }
                    },
                )
            }
            shown.forEach { section ->
                item(key = "header_${section.title}", contentType = "header") {
                    SectionTitle(sectionTitle(section.title), Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 2.dp), trailing = section.items.size.toString())
                }
                var from = 0
                rowSizes(section.items.size, perRow, canWiden).forEach { size ->
                    val row = section.items.subList(from, from + size)
                    from += size
                    item(key = "row_${section.title}_${row[0].name}", contentType = size) { ItemRow(row, slots = maxOf(size, perRow), textScale, onItemClick) }
                }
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

private fun sectionsOf(items: List<ItemUI>): List<Section> {
    val sections = mutableListOf<Section>()
    var title: String? = null
    var bodies = mutableListOf<ItemUI.Body>()
    fun close() {
        title?.let { if (bodies.isNotEmpty()) sections += Section(it, bodies) }
        bodies = mutableListOf()
    }
    items.forEach { item ->
        when (item) {
            is ItemUI.Header -> {
                close()
                title = item.type
            }

            is ItemUI.Body -> bodies += item
        }
    }
    close()
    return sections
}

@Composable
private fun sectionTitle(type: String): String = sectionTitleRes(type)?.let { stringResource(it) } ?: type

@Composable
private fun Top(query: String, onQueryChange: (query: String) -> Unit, sections: List<Section>, picked: String?, onPick: (title: String?) -> Unit) {
    Column {
        Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(stringResource(Res.string.items_title), Modifier.padding(end = 12.dp))
            SearchField(query = query, onQueryChange = onQueryChange, hint = stringResource(Res.string.search_item), modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .toScreenEdges(LIST_SIDE)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(stringResource(Res.string.items_all), picked == null, onClick = { onPick(null) }, count = sections.sumOf { it.items.size })
            sections.forEach { section ->
                FilterChip(sectionTitle(section.title), picked == section.title, onClick = { onPick(section.title) }, count = section.items.size)
            }
        }
    }
}

/** [slots] is how many tiles the width is divided by: a short row keeps its tiles the size of a full one. */
@Composable
private fun ItemRow(row: List<ItemUI.Body>, slots: Int, textScale: Float, onItemClick: (item: ItemUI.Body) -> Unit) {
    // one for the tiles of a row, they are of one size: it has many lines, and each of its own would draw them again
    val placeholder = painterResource(Res.drawable.item_placeholder)
    Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
        row.forEach { item -> ItemCard(item, placeholder, textScale, onItemClick, Modifier.weight(1f)) }
        repeat(slots - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun ItemCard(item: ItemUI.Body, placeholder: Painter, textScale: Float, onItemClick: (item: ItemUI.Body) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(ITEM_IMAGE_RATIO)
            .clip(StyleKit.chipShape)
            .background(StyleKit.tile)
            .clickable(role = Role.Button) { onItemClick(item) },
    ) {
        Picture(
            modifier = Modifier.fillMaxSize(),
            source = item.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = placeholder,
        )
        val fontSize = 12.sp * textScale
        BasicText(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 5.dp),
            text = item.title,
            style = LocalTextStyle.current.copy(fontSize = fontSize, lineHeight = 13.sp * textScale, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, color = Color.White),
            // a line more than most names take: "Aghanim's Shard - Consumable" with large letters
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            autoSize = WholeWords(fontSize),
        )
        item.cost?.let { cost ->
            NumberText(
                text = goldText(cost),
                fontSize = 15.sp * textScale,
                color = StyleKit.gold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}
