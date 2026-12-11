package n7.ad2.items.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import n7.ad2.android.DrawerPercentListener
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.SearchField
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.feature.items.ui.R
import n7.ad2.items.internal.model.ItemUI

private const val JUMP_INDEX = 20
private const val ITEM_IMAGE_RATIO = 88f / 64f
private val MIN_TILE_WIDTH = 132.dp
private val GAP = 6.dp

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
    drawerPercentListener: DrawerPercentListener?,
) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // без шторки (например в demo) экран всегда раскрыт, поэтому сразу отступаем от системных панелей
    var drawerPercent by remember { mutableFloatStateOf(if (drawerPercentListener == null) 1f else 0f) }
    // title of the only section shown, null shows all of them
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isTopScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val sections = remember(items) { sectionsOf(items) }
    // a search may leave nothing of the picked section: then every section is shown again
    val shown = sections.filter { it.title == picked }.ifEmpty { sections }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val perRow = (maxWidth / MIN_TILE_WIDTH).toInt().coerceAtLeast(3)
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(
                start = 4.dp,
                end = 4.dp,
                top = 6.dp + insetsTop * drawerPercent,
                bottom = 6.dp + insetsBottom * drawerPercent,
            ),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            item(key = "top", contentType = "top") {
                Top(
                    query = query,
                    onQueryChange = onQueryChange,
                    sections = sections,
                    picked = picked.takeIf { title -> shown.size == 1 && shown[0].title == title },
                    onPick = { title ->
                        picked = title
                        scope.launch { state.scrollToItem(0) }
                    },
                )
            }
            shown.forEach { section ->
                item(key = "header_${section.title}", contentType = "header") {
                    SectionTitle(section.title, Modifier.padding(start = 8.dp, top = 10.dp, bottom = 2.dp), trailing = section.items.size.toString())
                }
                var from = 0
                rowSizes(section.items.size, perRow).forEach { size ->
                    val row = section.items.subList(from, from + size)
                    from += size
                    item(key = "row_${section.title}_${row[0].name}", contentType = size) { ItemRow(row, slots = maxOf(size, perRow), onItemClick) }
                }
            }
        }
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

    DisposableEffect(drawerPercentListener) {
        val listener: (Float) -> Unit = { percent -> drawerPercent = percent }
        drawerPercentListener?.setDrawerPercentListener(listener)
        onDispose { drawerPercentListener?.removeDrawerPercentListener(listener) }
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
                title = item.data.title
            }

            is ItemUI.Body -> bodies += item
        }
    }
    close()
    return sections
}

@Composable
private fun Top(query: String, onQueryChange: (query: String) -> Unit, sections: List<Section>, picked: String?, onPick: (title: String?) -> Unit) {
    Column {
        Row(modifier = Modifier.padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.items_title),
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.3).sp,
                color = AppTheme.color.textColor,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .semantics { heading() },
            )
            SearchField(query = query, onQueryChange = onQueryChange, hint = stringResource(R.string.search_item), modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(stringResource(R.string.items_all), picked == null, onClick = { onPick(null) }, count = sections.sumOf { it.items.size })
            sections.forEach { section ->
                FilterChip(section.title, picked == section.title, onClick = { onPick(section.title) }, count = section.items.size)
            }
        }
    }
}

/** [slots] is how many tiles the width is divided by: a short row keeps its tiles the size of a full one. */
@Composable
private fun ItemRow(row: List<ItemUI.Body>, slots: Int, onItemClick: (item: ItemUI.Body) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
        row.forEach { item -> ItemCard(item, onItemClick, Modifier.weight(1f)) }
        repeat(slots - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun ItemCard(item: ItemUI.Body, onItemClick: (item: ItemUI.Body) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(ITEM_IMAGE_RATIO)
            .clip(StyleKit.chipShape)
            .background(StyleKit.tile)
            .clickable(role = Role.Button) { onItemClick(item) },
    ) {
        AsyncImage(
            modifier = Modifier.fillMaxSize(),
            model = item.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = painterResource(R.drawable.item_placeholder),
        )
        Text(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 5.dp),
            text = item.title,
            fontSize = 12.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        item.cost?.let { cost ->
            NumberText(
                text = cost.toString(),
                fontSize = 15.sp,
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
