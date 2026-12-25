package n7.ad2.hero.page.internal.responses

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.ModalBottomSheetLayout
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.Text
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import n7.ad2.core.ui.BackHandler
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.api.HeroResponses
import n7.ad2.hero.page.api.ResponsesViewModel.State
import n7.ad2.hero.page.api.foldsHeroBanner
import n7.ad2.hero.page.internal.responses.components.ResponseActionsSheet
import n7.ad2.hero.page.internal.responses.components.ResponseBodyItem
import n7.ad2.hero.page.resources.*
import org.jetbrains.compose.resources.stringResource

private const val PROGRESS_TICK_MS = 100L

@OptIn(ExperimentalMaterialApi::class)
@Composable
internal fun ResponsesScreen(responses: HeroResponses) {
    val viewModel = responses.viewModel
    val phone = responses.phone
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(ModalBottomSheetValue.Hidden, skipHalfExpanded = true)
    val listState = rememberLazyListState()
    // the sheet keeps the row key, so after a download the refreshed item is shown, not the stale one
    var sheetKey by rememberSaveable { mutableStateOf<String?>(null) }
    val player = remember(phone) { ResponsePlayer(phone) }
    // it changes ten times a second, so it is read only where it is drawn
    var playedPart by remember { mutableFloatStateOf(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // back closes the sheet first, the page is left only with the next press
    BackHandler(enabled = sheetState.isVisible) { scope.launch { sheetState.hide() } }

    LaunchedEffect(viewModel) { viewModel.load() }
    LaunchedEffect(viewModel, phone) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.errors.collect(phone::showError) } }
    // a closed tab and a hidden app are silent
    LifecycleStartEffect(player) { onStopOrDispose { player.stop() } }
    LaunchedEffect(player.playing) {
        playedPart = 0f
        if (player.playing == null) return@LaunchedEffect
        while (isActive) {
            playedPart = phone.progress()
            delay(PROGRESS_TICK_MS)
        }
    }

    val groups = (state as? State.Data)?.groups.orEmpty()
    val sheetGroup = groups.firstOrNull { group -> group.items.any { it.key == sheetKey } }
    val sheetItem = sheetGroup?.items?.firstOrNull { it.key == sheetKey }

    ModalBottomSheetLayout(
        sheetState = sheetState,
        sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        sheetBackgroundColor = StyleKit.tile,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        sheetContent = {
            if (sheetItem != null) {
                ResponseActionsSheet(
                    item = sheetItem,
                    category = sheetGroup.title,
                    isPlaying = player.playing == sheetItem.key,
                    progress = { playedPart },
                    isSaving = sheetItem.fileName in saving,
                    onPlayClick = { player.toggle(sheetItem) },
                    onSaveClick = { viewModel.save(sheetItem) },
                    onShareClick = phone.share?.let { share -> { viewModel.save(sheetItem, onSaved = share) } },
                    moreActions = responses.moreActions,
                )
            } else {
                // the sheet layout needs some content even while hidden
                Box(Modifier.height(1.dp))
            }
        },
    ) {
        when (val s = state) {
            State.Loading -> Unit
            is State.Error -> ErrorScreen(error = s.error)
            // the language switch in the banner stays, the other wiki may have the lines
            is State.Data -> if (groups.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(Res.string.responses_empty),
                        style = AppTheme.style.H5,
                        color = AppTheme.color.textSecondaryColor,
                        textAlign = TextAlign.Center,
                    )
                }
            } else Column(Modifier.fillMaxSize()) {
                Categories(groups = groups, listState = listState)
                ResponsesList(
                    groups = groups,
                    listState = listState,
                    playing = player.playing,
                    progress = { playedPart },
                    canShare = phone.share != null,
                    onPlay = player::toggle,
                    onMore = { item ->
                        sheetKey = item.key
                        scope.launch { sheetState.show() }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResponsesList(
    groups: List<ResponseGroup>,
    listState: LazyListState,
    playing: String?,
    progress: () -> Float,
    canShare: Boolean,
    onPlay: (HeroResponse) -> Unit,
    onMore: (HeroResponse) -> Unit,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .foldsHeroBanner(),
        contentPadding = PaddingValues(bottom = bottomInset + 16.dp),
    ) {
        groups.forEachIndexed { groupIndex, group ->
            // the category stays on top while its lines scroll, so it is clear what is playing
            stickyHeader(key = "t-$groupIndex-${group.title}") {
                SectionTitle(
                    title = group.title,
                    trailing = group.items.size.toString(),
                    modifier = Modifier
                        .background(AppTheme.color.background)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            group.items.forEachIndexed { index, item ->
                item(key = "b-$groupIndex-$index-${item.fileName}") {
                    ResponseBodyItem(
                        item = item,
                        isPlaying = playing == item.key,
                        progress = progress,
                        canShare = canShare,
                        onPlayClick = { onPlay(item) },
                        onMoreClick = { onMore(item) },
                    )
                }
            }
        }
    }
}

/** A chip jumps to its category, the highlighted one follows the scroll so it always names what is on screen. */
@Composable
private fun Categories(groups: List<ResponseGroup>, listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val sizes = remember(groups) { groups.map { it.items.size } }
    val current by remember(sizes) { derivedStateOf { groupAt(sizes, listState.firstVisibleItemIndex) } }
    val chipsState = rememberLazyListState()
    LaunchedEffect(current) { if (groups.isNotEmpty()) chipsState.animateScrollToItem(current) }
    LazyRow(
        state = chipsState,
        modifier = Modifier
            .fillMaxWidth()
            .nestedScroll(KeepsSidewaysDrag)
            .padding(top = 4.dp, bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(groups, key = { index, group -> "$index-${group.title}" }) { index, group ->
            FilterChip(
                text = group.title,
                count = group.items.size,
                isSelected = index == current,
                onClick = { scope.launch { listState.animateScrollToItem(headerIndex(sizes, index)) } },
            )
        }
    }
}

/** A row that is scrolled to its end does not give the rest of the drag to the pager, so the tab stays. */
private object KeepsSidewaysDrag : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = Offset(available.x, 0f)
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(available.x, 0f)
}
