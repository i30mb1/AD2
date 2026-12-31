package n7.ad2.news.internal.compose

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.Icon
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.core.ui.compose.view.LoadingAnimation
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.isCut
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.core.ui.compose.view.toScreenEdges
import n7.ad2.items.domain.model.PatchEntry
import n7.ad2.items.domain.model.PatchMark
import n7.ad2.items.domain.model.PatchNote
import n7.ad2.items.domain.model.PatchPart
import n7.ad2.items.domain.model.PatchSectionKind
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.news.internal.PatchRow
import n7.ad2.news.internal.PatchViewModel
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The eyes lose the beginning of the next line when the lines are longer. */
private val WIDEST_TEXT = 720.dp

/** Under the last line there is room for the round button "to the top". */
private val UNDER_BUTTON = 68.dp

/** A chip is lower than a finger, so the rows of them stand apart. */
private val CHIP_GAP = 14.dp

private val NOTE_LINE = 20.sp
private const val HERO_RATIO = 16f / 9f
private const val ITEM_RATIO = 11f / 8f

/** Longer explanations are tables of numbers. */
private const val INFO_LINES = 4
private const val JUMP_INDEX = 20
private const val PATCH_SITE = "https://www.dota2.com/patches/"

/** @param onSection null is all of them */
@Composable
internal fun PatchScreen(
    state: PatchViewModel.State,
    onBack: () -> Unit,
    onVersion: (version: String) -> Unit,
    onSection: (section: PatchSectionKind?) -> Unit,
    onRetry: () -> Unit,
    onTarget: (target: PatchTarget) -> Unit,
) {
    val list = rememberLazyListState()
    OpenAtStart(state.start, list)
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .statusBarsPadding(),
    ) {
        PatchBar(state, onBack)
        BoxWithConstraints(Modifier.weight(1f)) {
            val side = maxOf(12.dp, (maxWidth - WIDEST_TEXT) / 2)
            val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = side, end = side, bottom = bottom + UNDER_BUTTON),
            ) {
                item(key = "chips", contentType = "chips") {
                    Column(Modifier.padding(top = 4.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
                        if (state.versions.size > 1) {
                            Versions(state.versions, state.version, Modifier.toScreenEdges(side), PaddingValues(horizontal = side)) { version ->
                                list.requestScrollToItem(0)
                                onVersion(version)
                            }
                        }
                        if (state.sections.size > 1) {
                            Sections(state.sections, state.section) { section ->
                                list.requestScrollToItem(0)
                                onSection(section)
                            }
                        }
                    }
                }
                rows(state.rows, onTarget)
                when {
                    // the kept text stays while the corrected one is on its way
                    state.rows.isNotEmpty() -> item(key = "site", contentType = "site") { OpenOriginalButton(PATCH_SITE + state.version, Modifier.padding(top = 24.dp)) }
                    state.isError -> item(key = "error", contentType = "error") { ErrorBlock(stringResource(Res.string.news_patch_error), onRetry) }
                    state.isLoading -> item(key = "loading", contentType = "loading") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingAnimation() }
                    }
                }
            }
            ToTop(list, Modifier.align(Alignment.BottomStart))
        }
    }
}

/** The page came for one hero: it begins with him, right under the name of the section, which stays over the list. */
@Composable
private fun OpenAtStart(start: Int?, list: LazyListState) {
    var isOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(start) {
        if (start == null || isOpened) return@LaunchedEffect
        isOpened = true
        // the chips are the first in the list
        val index = start + 1
        list.scrollToItem(index)
        // large letters make it two lines
        val section = list.layoutInfo.visibleItemsInfo.find { it.contentType == PatchRow.Section::class }
        list.scrollToItem(index, -(section?.size ?: 0))
    }
}

@Composable
private fun ToTop(list: LazyListState, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val isScrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    ScrollToTopFab(
        isVisible = isScrolled,
        onClick = {
            scope.launch {
                if (list.firstVisibleItemIndex > JUMP_INDEX) list.scrollToItem(JUMP_INDEX)
                list.animateScrollToItem(0)
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun PatchBar(state: PatchViewModel.State, onBack: () -> Unit) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        TileButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.news_back), onBack, size = 48.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            BasicText(
                text = stringResource(Res.string.news_patch, state.version),
                style = LocalTextStyle.current.copy(fontWeight = FontWeight.Black, color = AppTheme.color.textColor, lineHeight = TextUnit.Unspecified),
                maxLines = 1,
                autoSize = FittingLetters(smallest = 10.sp, largest = 20.sp),
                modifier = Modifier.semantics { heading() },
            )
            if (state.date.isNotEmpty()) Text(state.date, style = AppTheme.style.body, color = AppTheme.color.textSecondaryColor)
        }
    }
}

@Composable
private fun Versions(versions: List<String>, selected: String, modifier: Modifier, padding: PaddingValues, onVersion: (String) -> Unit) {
    LazyRow(modifier.selectableGroup(), contentPadding = padding, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(versions, key = { it }) { version -> FilterChip(version, version == selected, onClick = { onVersion(version) }) }
    }
}

@Composable
private fun Sections(sections: List<PatchViewModel.SectionChip>, selected: PatchSectionKind?, onSection: (PatchSectionKind?) -> Unit) {
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
        FilterChip(stringResource(Res.string.news_patch_all), selected == null, onClick = { onSection(null) })
        sections.forEach { section -> FilterChip(stringResource(section.kind.title), selected == section.kind, onClick = { onSection(section.kind) }, count = section.count) }
    }
}

private fun LazyListScope.rows(rows: List<PatchRow>, onTarget: (PatchTarget) -> Unit) {
    val sections = rows.indices.filter { rows[it] is PatchRow.Section }
    sections.forEachIndexed { number, at ->
        val section = rows[at] as PatchRow.Section
        stickyHeader(key = section.key, contentType = PatchRow.Section::class) { SectionName(section) }
        val lines = rows.subList(at + 1, sections.getOrElse(number + 1) { rows.size })
        items(lines, key = { it.key }, contentType = { it::class }) { row ->
            when (row) {
                is PatchRow.Section -> Unit
                is PatchRow.Entry -> if (row.entry.isHeading) Heading(row.entry.title) else Entry(row.entry, onTarget)
                is PatchRow.Part -> Part(row.part)
                is PatchRow.Note -> Note(row.note)
            }
        }
    }
}

@Composable
private fun SectionName(section: PatchRow.Section) {
    Box(Modifier.background(AppTheme.color.background).padding(vertical = 8.dp)) {
        SectionTitle(stringResource(if (section.kind == PatchSectionKind.NEUTRAL_ITEMS) Res.string.news_patch_neutral_items else section.kind.title), trailing = section.count?.toString())
    }
}

@Composable
private fun Heading(title: String) = Text(
    text = title,
    fontSize = 18.sp,
    lineHeight = 23.sp,
    fontWeight = FontWeight.Bold,
    color = AppTheme.color.textColor,
    modifier = Modifier
        .padding(top = 14.dp, bottom = 4.dp)
        .semantics { heading() },
)

@Composable
private fun Entry(entry: PatchEntry, onTarget: (PatchTarget) -> Unit) {
    val target = entry.target
    Row(
        modifier = Modifier
            .padding(top = 12.dp, bottom = 4.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(StyleKit.tileShape)
            .background(StyleKit.tile)
            .then(if (target != null) Modifier.clickable(role = Role.Button) { onTarget(target) } else Modifier)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        entry.image?.let { image ->
            Picture(
                source = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .height(40.dp)
                    .aspectRatio(if (target is PatchTarget.Hero) HERO_RATIO else ITEM_RATIO)
                    .clip(AppTheme.shape.small),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                color = AppTheme.color.textColor,
                modifier = Modifier.semantics { heading() },
            )
            entry.mark?.let { Mark(it) }
        }
        if (target != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppTheme.color.textSecondaryColor, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Mark(mark: PatchMark) = Text(
    text = mark.text,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.Bold,
    color = if (mark.isNew) StyleKit.good else StyleKit.gold,
)

/** An ability or the talents: the lines under it are about them. */
@Composable
private fun Part(part: PatchPart) {
    Row(Modifier.padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        part.image?.let { Picture(source = it, contentDescription = null, modifier = Modifier.size(24.dp).clip(AppTheme.shape.small)) }
        Text(
            text = part.title ?: stringResource(Res.string.news_patch_talents),
            style = AppTheme.style.H5,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            color = AppTheme.color.textColor,
        )
    }
}

@Composable
private fun Note(note: PatchNote) {
    if (note.isTitle) {
        Text(
            text = note.text,
            style = AppTheme.style.H5,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            color = AppTheme.color.textColor,
            modifier = Modifier
                .padding(top = 12.dp, bottom = 2.dp)
                .semantics { heading() },
        )
        return
    }
    Row(
        Modifier
            .padding(start = 16.dp * note.indent, top = 3.dp, bottom = 3.dp)
            .semantics(mergeDescendants = true) { },
    ) {
        // at the middle of the first line, whatever the size of the letters is
        Box(Modifier.height(with(LocalDensity.current) { NOTE_LINE.toDp() }), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (note.indent == 0) AppTheme.color.primary else StyleKit.faint),
            )
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(text = note.text, style = AppTheme.style.H5, lineHeight = NOTE_LINE, color = bodyColor)
            note.info?.let { Info(it) }
        }
    }
}

/** Why it is so or what comes out of it. A long one is folded: the next change is what the player looks for. */
@Composable
private fun Info(text: String) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var isLong by rememberSaveable { mutableStateOf(false) }
    Column(if (isLong) Modifier.clickable { isOpen = !isOpen } else Modifier) {
        Text(
            text = text,
            style = AppTheme.style.body,
            lineHeight = 17.sp,
            color = StyleKit.faint,
            maxLines = if (isOpen) Int.MAX_VALUE else INFO_LINES,
            overflow = TextOverflow.Ellipsis,
            // an open one has no place to be cut at, a turned phone may have more of it
            onTextLayout = { if (!isOpen) isLong = it.isCut() },
        )
        if (isLong && !isOpen) {
            Text(stringResource(Res.string.news_patch_more), style = AppTheme.style.body, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor, modifier = Modifier.padding(vertical = 4.dp))
        }
    }
}

/** For a chip: the name of the section over the list has more room. */
private val PatchSectionKind.title: StringResource
    get() = when (this) {
        PatchSectionKind.HEROES -> Res.string.news_patch_heroes
        PatchSectionKind.ITEMS -> Res.string.news_patch_items
        PatchSectionKind.NEUTRAL_ITEMS -> Res.string.news_patch_neutral
        PatchSectionKind.GENERAL -> Res.string.news_patch_general
        PatchSectionKind.CREEPS -> Res.string.news_patch_creeps
    }
