package n7.ad2.hero.page.internal.info

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.ModalBottomSheetLayout
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import n7.ad2.core.ui.BackHandler
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.LoadingAnimation
import n7.ad2.core.ui.compose.view.PatchLine
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.hero.page.api.foldsHeroBanner
import n7.ad2.hero.page.internal.guides.domain.vo.VOGuide
import n7.ad2.hero.page.internal.info.components.AGHANIM_TAB
import n7.ad2.hero.page.internal.info.components.AbilityBar
import n7.ad2.hero.page.internal.info.components.AbilityPanel
import n7.ad2.hero.page.internal.info.components.AghanimPanel
import n7.ad2.hero.page.internal.info.components.ChangesSection
import n7.ad2.hero.page.internal.info.components.CountersSection
import n7.ad2.hero.page.internal.info.components.FacetsSection
import n7.ad2.hero.page.internal.info.components.HeroNumbersCard
import n7.ad2.hero.page.internal.info.components.InfoDivider
import n7.ad2.hero.page.internal.info.components.ItemsSection
import n7.ad2.hero.page.internal.info.components.KeyItemsCard
import n7.ad2.hero.page.internal.info.components.LoreSection
import n7.ad2.hero.page.internal.info.components.StrategySection
import n7.ad2.hero.page.internal.info.components.TalentsSection
import n7.ad2.hero.page.internal.info.components.revealTransition
import n7.ad2.hero.page.internal.info.domain.vo.InfoRow
import n7.ad2.hero.page.internal.info.domain.vo.VOAbilityGroup
import n7.ad2.hero.page.internal.info.domain.vo.VOHeroInfo
import n7.ad2.hero.page.internal.info.domain.vo.about
import n7.ad2.hero.page.internal.info.domain.vo.aghanim
import n7.ad2.hero.page.internal.info.domain.vo.hotkeys
import n7.ad2.hero.page.internal.info.domain.vo.keyItems
import n7.ad2.hero.page.internal.info.domain.vo.rows
import n7.ad2.hero.page.internal.matchups.MatchupLists
import n7.ad2.hero.page.internal.matchups.MatchupsCards
import n7.ad2.hero.page.internal.matchups.VOMatchups
import n7.ad2.hero.page.internal.matchups.matchupsSource
import n7.ad2.hero.page.resources.*
import n7.ad2.heroes.domain.model.Ability
import n7.ad2.heroes.domain.model.PatchChange
import n7.ad2.heroes.domain.model.PatchNote
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal sealed interface InfoState {
    /**
     * [guide] arrives later from the internet, without it the page simply has no items.
     *
     * @param newerPatch the patch that has changed the hero after the texts of the page were written
     */
    data class Data(val info: VOHeroInfo, val guide: VOGuide?, val matchups: VOMatchups?, val newerPatch: String? = null) : InfoState
    data class Error(val error: Throwable) : InfoState
    data object Loading : InfoState
}

@Composable
internal fun HeroInfoScreen(state: InfoState, onPatch: (version: String) -> Unit) = when (state) {
    InfoState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingAnimation() }
    is InfoState.Error -> ErrorScreen(error = state.error)
    is InfoState.Data -> HeroInfoContent(state.info, state.guide, state.matchups, state.newerPatch, onPatch)
}

/**
 * Laid out like the hero page of the game: the hero in numbers, the abilities one at a time with a separate entry for
 * Aghanim's Scepter and Shard, talents, then the matchups and the items. Rarely needed parts are
 * rows at the bottom, each opening in a sheet.
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
internal fun HeroInfoContent(info: VOHeroInfo, guide: VOGuide?, matchups: VOMatchups?, newerPatch: String? = null, onPatch: (version: String) -> Unit = {}) {
    val rows = info.rows(hasMatchups = matchups != null)
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(ModalBottomSheetValue.Hidden, skipHalfExpanded = true)
    var openedRowName by rememberSaveable { mutableStateOf<String?>(null) }
    // the matchups section opens the counters sheet too, without a row of its own
    val openedRow = InfoRow.entries.firstOrNull { it.name == openedRowName }

    var level by rememberSaveable { mutableIntStateOf(1) }
    val abilities = info.abilityGroups.flatMap { it.abilities }
    val defaultTab = info.abilityGroups.firstOrNull { it.group == VOAbilityGroup.Group.MAIN }?.abilities?.firstOrNull()?.name
        ?: abilities.firstOrNull()?.name
        ?: AGHANIM_TAB
    var selectedTab by rememberSaveable { mutableStateOf(defaultTab) }
    val selected = selectedTab.takeIf { tab -> tab == AGHANIM_TAB || abilities.any { it.name == tab } } ?: defaultTab

    BackHandler(enabled = sheetState.isVisible) { scope.launch { sheetState.hide() } }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ModalBottomSheetLayout(
        sheetState = sheetState,
        sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        sheetBackgroundColor = StyleKit.tile,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        sheetContent = {
            // the rows share one sheet, each of them opens it from its title
            val sheetScroll = key(openedRowName) { rememberScrollState() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .verticalScroll(sheetScroll)
                    .padding(top = 16.dp, bottom = bottomInset + 16.dp),
            ) {
                if (openedRow != null) {
                    val source = matchups?.takeIf { openedRow == InfoRow.COUNTERS }?.let { stringResource(Res.string.matchups_usual, it.winrate) }
                    Heading(stringResource(openedRow.title), source)
                    RowContent(openedRow, info, matchups)
                } else {
                    // the sheet layout needs some content even while hidden
                    Box(Modifier.height(1.dp))
                }
            }
        },
    ) {
        InfoPage(
            info = info,
            guide = guide,
            matchups = matchups,
            newerPatch = newerPatch,
            onPatch = onPatch,
            rows = rows,
            level = level,
            onLevelChange = { level = it },
            selectedTab = selected,
            onSelectTab = { selectedTab = it },
            onOpenRow = { row ->
                openedRowName = row.name
                scope.launch { sheetState.show() }
            },
        )
    }
}

@Composable
private fun InfoPage(
    info: VOHeroInfo,
    guide: VOGuide?,
    matchups: VOMatchups?,
    newerPatch: String?,
    onPatch: (version: String) -> Unit,
    rows: List<InfoRow>,
    level: Int,
    onLevelChange: (Int) -> Unit,
    selectedTab: String,
    onSelectTab: (String) -> Unit,
    onOpenRow: (InfoRow) -> Unit,
) {
    val description = info.description
    val aghanim = remember(description) { description.abilities.aghanim() }
    val hotkeys = remember(description) { description.abilities.hotkeys() }
    val keyItems = guide?.keyItems().orEmpty()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .foldsHeroBanner()
            .verticalScroll(rememberScrollState())
            .padding(top = 6.dp, bottom = bottomInset + 16.dp),
    ) {
        // the numbers under it may be old already
        if (newerPatch != null) PatchLine(newerPatch, onClick = { onPatch(newerPatch) }, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp))
        HeroNumbersCard(description, level, onLevelChange)

        Heading(stringResource(Res.string.info_abilities))
        AbilityBar(info.abilityGroups, hotkeys, aghanim, selectedTab, onSelectTab)
        Box(Modifier.height(16.dp))
        AnimatedContent(targetState = selectedTab, transitionSpec = { revealTransition() }, label = "ability panel") { tab ->
            if (tab == AGHANIM_TAB) {
                AghanimPanel(aghanim, hotkeys)
            } else {
                info.abilityGroups.flatMap { it.abilities }.firstOrNull { it.name == tab }?.let { ability ->
                    AbilityPanel(ability, description.talents.about(ability), description.changes.of(ability))
                }
            }
        }

        if (description.talents.isNotEmpty()) {
            Heading(stringResource(Res.string.info_talents))
            TalentsSection(description.talents)
        }
        if (matchups != null) {
            Heading(stringResource(Res.string.info_counters), source = matchupsSource(matchups))
            MatchupsCards(matchups) { onOpenRow(InfoRow.COUNTERS) }
        }
        if (keyItems.isNotEmpty()) {
            Heading(stringResource(Res.string.info_items_title), source = OPENDOTA)
            KeyItemsCard(keyItems)
        }
        if (rows.isNotEmpty()) {
            InfoDivider(Modifier.padding(top = 22.dp))
            rows.forEach { row ->
                MoreRow(stringResource(row.title), row.hint(info)) { onOpenRow(row) }
                InfoDivider()
            }
        }
    }
}

private fun List<PatchChange>.of(ability: Ability): List<Pair<PatchChange, List<PatchNote>>> = mapNotNull { change ->
    change.abilities.firstOrNull { it.abilityName == ability.name }?.let { change to it.notes }
}

@Composable
private fun Heading(text: String, source: String? = null) {
    SectionTitle(text, Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp), trailing = source)
}

@Composable
private fun MoreRow(title: String, hint: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = AppTheme.color.textColor, modifier = Modifier.weight(1f))
        if (hint != null) {
            Text(
                text = hint,
                fontSize = 12.sp,
                color = AppTheme.color.textSecondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Icon(
            imageVector = Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = AppTheme.color.textSecondaryColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun RowContent(row: InfoRow, info: VOHeroInfo, matchups: VOMatchups?) {
    val description = info.description
    when (row) {
        InfoRow.FACETS -> FacetsSection(description.facets)
        InfoRow.COUNTERS -> {
            // real matchups first: the RU wiki mostly has an unfilled template there
            if (matchups != null) MatchupLists(matchups, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            if (description.wiki.counters.isNotEmpty()) CountersSection(description.wiki)
        }
        InfoRow.ITEMS -> ItemsSection(description.wiki)
        InfoRow.TIPS -> StrategySection(description.wiki)
        InfoRow.CHANGES -> ChangesSection(description.changes)
        InfoRow.LORE -> LoreSection(description.bio, description.trivia)
    }
}

private const val OPENDOTA = "OpenDota"

private val InfoRow.title: StringResource
    get() = when (this) {
        InfoRow.FACETS -> Res.string.info_facets
        InfoRow.TIPS -> Res.string.info_strategy
        InfoRow.ITEMS -> Res.string.info_items
        InfoRow.COUNTERS -> Res.string.info_counters
        InfoRow.CHANGES -> Res.string.info_changes
        InfoRow.LORE -> Res.string.info_lore
    }

/** A glimpse of what is inside, so it is clear whether the row is worth opening. */
private fun InfoRow.hint(info: VOHeroInfo): String? {
    val description = info.description
    return when (this) {
        InfoRow.FACETS -> description.facets.joinToString(" · ") { it.name }
        InfoRow.ITEMS -> description.wiki.recommendedItems.flatMap { it.entries }.count { it.name != null }.takeIf { it > 0 }?.toString()
        InfoRow.CHANGES -> description.changes.firstOrNull()?.patch
        InfoRow.TIPS, InfoRow.COUNTERS, InfoRow.LORE -> null
    }
}
