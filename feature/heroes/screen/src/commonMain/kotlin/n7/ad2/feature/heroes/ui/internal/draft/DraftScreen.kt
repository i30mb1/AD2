package n7.ad2.feature.heroes.ui.internal.draft

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import n7.ad2.core.ui.BackHandler
import n7.ad2.core.ui.KeepScreenOn
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.core.ui.compose.view.SearchField
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.core.ui.compose.view.toScreenEdges
import n7.ad2.core.ui.shortDayText
import n7.ad2.feature.heroes.ui.internal.HeroGrid
import n7.ad2.feature.heroes.ui.internal.HeroGroup
import n7.ad2.feature.heroes.ui.internal.LIST_SIDE
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.Role
import n7.ad2.heroes.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val SIDE = 12.dp

/** An advised hero with his reasons is read well on this width, large letters need more. */
private val WIDTH_OF_PICK = 300.dp
private const val MOST_COLUMNS = 3
private const val WIDER_LETTERS = 1.35f

/** The heroes are picked for two or three minutes, a page that is forgotten lets the phone sleep. */
private const val SLEEP_AFTER = 5 * 60_000L

/** @property onRole null is every role */
internal class DraftActions(
    val onBack: () -> Unit = {},
    val onSearch: (text: String) -> Unit = {},
    val onAdd: (enemy: VOHero.Body) -> Unit = {},
    val onRemove: (enemy: VOHero.Body) -> Unit = {},
    val onReset: () -> Unit = {},
    val onRole: (role: Role?) -> Unit = {},
    val onHero: (name: String) -> Unit = {},
)

/** @param choice of the next enemy, it opens over the page */
@Composable
internal fun DraftScreen(state: DraftViewModel.State, choice: List<HeroGroup>, query: String, actions: DraftActions) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyGridState()
    StayAwake(state.enemies)
    BackHandler(enabled = isChoosing) { isChoosing = false }
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .statusBarsPadding(),
    ) {
        if (isChoosing) {
            Choice(
                choice = choice,
                query = query,
                onSearch = actions.onSearch,
                onEnemy = { enemy ->
                    actions.onAdd(enemy)
                    isChoosing = false
                },
                onBack = { isChoosing = false },
            )
        } else {
            Draft(
                state = state,
                list = list,
                actions = actions,
                onAdd = {
                    actions.onSearch("")
                    isChoosing = true
                },
            )
        }
    }
}

/** The player looks at the monitor until the next enemy is picked. */
@Composable
private fun StayAwake(enemies: List<VOHero.Body>) {
    var isAwake by remember { mutableStateOf(true) }
    LaunchedEffect(enemies) {
        isAwake = true
        delay(SLEEP_AFTER)
        isAwake = false
    }
    KeepScreenOn(isAwake)
}

// ---- the choice of an enemy

@Composable
private fun Choice(choice: List<HeroGroup>, query: String, onSearch: (String) -> Unit, onEnemy: (VOHero.Body) -> Unit, onBack: () -> Unit) {
    Row(Modifier.padding(horizontal = SIDE, vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        TileButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.draft_back), onBack, size = 48.dp)
        SearchField(query, onSearch, hint = stringResource(Res.string.draft_search), modifier = Modifier.weight(1f))
    }
    if (choice.isEmpty() && query.isNotEmpty()) Words(Res.string.draft_not_found, Modifier.padding(horizontal = SIDE))
    // the keyboard is among the insets: the last heroes are scrolled out from under it
    val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    HeroGrid(choice, rememberLazyGridState(), PaddingValues(start = LIST_SIDE, end = LIST_SIDE, bottom = bottom + SIDE), onEnemy, Modifier.fillMaxSize())
}

// ---- the enemies and the advice

@Composable
private fun Draft(state: DraftViewModel.State, list: LazyGridState, actions: DraftActions, onAdd: () -> Unit) {
    Row(Modifier.padding(horizontal = SIDE, vertical = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        TileButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.draft_back), actions.onBack, size = 48.dp)
        BasicText(
            text = stringResource(Res.string.draft_title),
            style = LocalTextStyle.current.copy(fontWeight = FontWeight.Black, color = AppTheme.color.textColor, lineHeight = TextUnit.Unspecified),
            maxLines = 1,
            autoSize = FittingLetters(smallest = 10.sp, largest = 20.sp),
            modifier = Modifier.semantics { heading() },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val letters = LocalDensity.current.fontScale.coerceIn(1f, WIDER_LETTERS)
        val columns = (maxWidth / (WIDTH_OF_PICK * letters)).toInt().coerceIn(1, MOST_COLUMNS)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = list,
            contentPadding = PaddingValues(start = SIDE, end = SIDE, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + SIDE),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            row("enemies") { Enemies(state.enemies, onAdd, actions.onRemove, actions.onReset) }
            if (state.enemies.isEmpty()) row("hint") { Words(Res.string.draft_hint) }
            state.advice?.let { advice(it, actions) }
        }
    }
}

private fun LazyGridScope.advice(advice: DraftViewModel.Advice, actions: DraftActions) {
    row("title") { SectionTitle(stringResource(Res.string.draft_advised), Modifier.padding(top = 10.dp)) }
    if (advice.roles.isNotEmpty()) row("roles") { Roles(advice.roles, advice.role, actions.onRole) }
    items(advice.picks, key = { it.heroName }, contentType = { "pick" }) { pick -> Pick(pick, actions.onHero) }
    if (advice.picks.isEmpty()) {
        row("nobody") { Words(if (advice.role == null) Res.string.draft_nobody else Res.string.draft_nobody_role) }
    } else {
        row("source") {
            Text(
                text = stringResource(Res.string.draft_source, shortDayText(advice.day)),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = StyleKit.faint,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** From one edge to the other, what is in it may be narrower. There is one of a kind. */
private fun LazyGridScope.row(name: String, content: @Composable () -> Unit) =
    item(key = name, span = { GridItemSpan(maxLineSpan) }, contentType = name) { Box { content() } }

@Composable
private fun Words(text: StringResource, modifier: Modifier = Modifier) =
    Text(stringResource(text), modifier.padding(vertical = 8.dp), style = AppTheme.style.H5, lineHeight = 20.sp, color = AppTheme.color.textSecondaryColor)

@Composable
private fun Roles(roles: List<Role>, picked: Role?, onRole: (Role?) -> Unit) {
    Row(
        modifier = Modifier
            .toScreenEdges(SIDE)
            .horizontalScroll(rememberScrollState())
            .fillMaxWidth()
            .padding(horizontal = SIDE)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilterChip(stringResource(Res.string.heroes_all), picked == null, onClick = { onRole(null) })
        roles.forEach { role -> FilterChip(stringResource(role.title), picked == role, onClick = { onRole(role) }) }
    }
}

private val Role.title: StringResource
    get() = when (this) {
        Role.CARRY -> Res.string.role_carry
        Role.SUPPORT -> Res.string.role_support
        Role.NUKER -> Res.string.role_nuker
        Role.DISABLER -> Res.string.role_disabler
        Role.JUNGLER -> Res.string.role_jungler
        Role.DURABLE -> Res.string.role_durable
        Role.ESCAPE -> Res.string.role_escape
        Role.PUSHER -> Res.string.role_pusher
        Role.INITIATOR -> Res.string.role_initiator
    }
