package n7.ad2.companion.internal.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.Item
import n7.ad2.companion.engine.Part
import n7.ad2.companion.engine.Plate
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.goldText
import org.jetbrains.compose.resources.stringResource

/**
 * What is being built and what else is worth it.
 *
 * @param respawn seconds until the dead hero is back: the player looks here while waiting
 * @param options what is worth building, the goal may be among them
 * @param against Valve name of an item -> the enemy it is bought against
 * @param owned Valve names of what the player has and how many of them
 */
@Composable
internal fun PickPage(
    goal: Plate.Goal?,
    options: List<Item>,
    against: Map<String, Hero>,
    respawn: Int?,
    owned: Map<String, Int>,
    catalog: Catalog,
    onPick: (Item) -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
) {
    val others = options.filter { it.valve != goal?.item?.valve }
    Page(
        header = {
            PageHeader(stringResource(Res.string.companion_pick_title), onBack) {
                if (respawn != null) {
                    val label = stringResource(Res.string.companion_respawn)
                    Number(clockText(respawn), 34, Modifier.padding(end = 8.dp).semantics { contentDescription = label })
                }
            }
        },
    ) { bottom ->
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 14.dp, bottom = bottom)) {
            if (goal != null) item { CurrentGoal(goal, against[goal.item.valve]) }
            if (others.isNotEmpty()) item { Heading(stringResource(Res.string.companion_pick_others), 24, Modifier.padding(top = 18.dp, bottom = 10.dp)) }
            items(others, key = Item::valve) { item ->
                HairLine()
                OtherGoal(item, against[item.valve], ownedParts(item, owned).zip(item.parts) { isOwned, part -> catalog.item(part) to isOwned }, onPick)
            }
            item {
                HairLine()
                Row(Modifier.fillMaxWidth().tap(rowShape, onClick = onSearch).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Body(stringResource(Res.string.companion_pick_search), 18, Modifier.weight(1f), weight = FontWeight.Medium)
                    Glyph(Res.drawable.companion_ic_next, 24.dp, color = Palette.dim)
                }
            }
        }
    }
}

@Composable
private fun CurrentGoal(goal: Plate.Goal, enemy: Hero?) {
    Column(Modifier.wider().plate().padding(horizontal = 20.dp, vertical = 18.dp), Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ItemPicture(goal.item, 72.dp)
            Column(Modifier.weight(1f)) {
                Body(stringResource(Res.string.companion_pick_current), 14, color = Palette.gold, weight = FontWeight.SemiBold)
                NameAndPrice(goal.item, 20)
                Against(enemy)
            }
        }
        if (goal.parts.size > 1) Parts(goal)
        HairLine()
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (goal.isBought) {
                Body(stringResource(Res.string.companion_bought_all), 17, weight = FontWeight.Medium)
                return@Row
            }
            val next = goal.buy?.let { stringResource(Res.string.companion_pick_next, it.name) } ?: stringResource(Res.string.companion_pick_next_recipe)
            val isKeptForBuyback = goal.late?.cooldown == null && goal.late != null
            val missing = if (isKeptForBuyback) Res.string.companion_pick_missing_buyback else Res.string.companion_pick_missing
            val gold = if (goal.missingGold > 0) stringResource(missing, goldText(goal.missingGold)) else stringResource(Res.string.companion_pick_enough)
            Body(next, 17, Modifier.weight(1f), weight = FontWeight.Medium)
            Body(gold, 17, color = Palette.gold, weight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Parts(goal: Plate.Goal) {
    val isSmall = goal.parts.size > 3
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
        goal.parts.forEachIndexed { i, part ->
            val isNext = i == goal.next && !part.isOwned
            Column(Modifier.weight(if (isNext) 1.45f else 1f)) {
                ItemPicture(
                    item = part.item,
                    width = if (isSmall) (if (isNext) 58 else 44).dp else (if (isNext) 72 else 52).dp,
                    isOwned = part.isOwned,
                    isLater = !part.isOwned && !isNext,
                    description = itemName(part.item),
                )
                Segment(if (part.isOwned) 1f else if (isNext) goal.progress else 0f, if (isNext) SegmentLook.HOT else SegmentLook.QUIET, Modifier.padding(top = 12.dp, bottom = 10.dp))
                PartPrice(part, isNext)
            }
        }
    }
}

@Composable
private fun PartPrice(part: Part, isNext: Boolean) {
    if (part.isOwned) {
        Body(stringResource(Res.string.companion_pick_owned), 16, color = Palette.green, weight = FontWeight.Medium, maxLines = 1)
    } else {
        Body(goldText(part.cost), 16, color = if (isNext) Palette.gold else Palette.dim, weight = if (isNext) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}

/** Which parts of an item are bought, every bought one counts for one place. */
internal fun ownedParts(item: Item, owned: Map<String, Int>): List<Boolean> {
    val left = owned.toMutableMap()
    return item.parts.map { part -> (left[part] ?: 0).also { left[part] = it - 1 } > 0 }
}

/** @param parts with true for those that are bought already */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OtherGoal(item: Item, enemy: Hero?, parts: List<Pair<Item?, Boolean>>, onPick: (Item) -> Unit) {
    Row(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
        ItemPicture(item, 64.dp)
        Column(Modifier.weight(1f)) {
            NameAndPrice(item, 18)
            Against(enemy)
            if (parts.isNotEmpty()) {
                FlowRow(Modifier.padding(top = 8.dp, bottom = 6.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                    parts.forEach { (part, isOwned) -> if (part != null) ItemPicture(part, 40.dp, isOwned = isOwned, description = part.name) }
                    if (item.recipeCost > 0) ItemPicture(null, 40.dp, description = itemName(null))
                }
            }
        }
        RoundButton(Res.drawable.companion_ic_add, stringResource(Res.string.companion_pick_build, item.name), { onPick(item) }, Modifier.align(Alignment.CenterVertically).offset(8.dp))
    }
}

@Composable
private fun Against(enemy: Hero?) {
    if (enemy != null) Body(stringResource(Res.string.companion_item_against, enemy.name), 15, color = Palette.dim, maxLines = 2)
}

@Composable
private fun NameAndPrice(item: Item, size: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Body(item.name, size, Modifier.weight(1f), weight = FontWeight.SemiBold, maxLines = 2)
        Number(goldText(item.cost), if (size > 18) 26 else 24, color = Palette.gold)
    }
}

/** @param onTyped the keyboard is another window: its touches are not seen here */
@Composable
internal fun SearchPage(items: List<Item>, onPick: (Item) -> Unit, onTyped: () -> Unit, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(items, query) { items.filter { it.name.contains(query.trim(), ignoreCase = true) } }
    Page(header = { PageHeader(stringResource(Res.string.companion_pick_search), onBack) }) { bottom ->
        val onQuery = { text: String ->
            query = text
            onTyped()
        }
        SearchField(query, onQuery, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp))
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = bottom)) {
            items(found, key = Item::valve) { item ->
                Row(Modifier.fillMaxWidth().tap(rowShape) { onPick(item) }.heightIn(min = 60.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    ItemPicture(item, 52.dp)
                    Body(item.name, 18, Modifier.weight(1f), weight = FontWeight.Medium)
                    Number(goldText(item.cost), 24, color = Palette.gold)
                }
                HairLine()
            }
            if (found.isEmpty()) item { Body(stringResource(Res.string.companion_search_empty), 18, Modifier.fillMaxWidth().padding(top = 40.dp), Palette.dim, align = TextAlign.Center) }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier) {
    val focus = LocalFocusManager.current
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).border(1.dp, Palette.outline, CircleShape).padding(start = 18.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(Res.drawable.companion_ic_search, 22.dp, color = Palette.dim)
        Box(Modifier.weight(1f), Alignment.CenterStart) {
            val hint = stringResource(Res.string.companion_search_hint)
            if (query.isEmpty()) Body(hint, 18, color = Palette.dim, maxLines = 1)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Palette.ink),
                cursorBrush = SolidColor(Palette.gold),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            )
        }
        if (query.isNotEmpty()) {
            Box(Modifier.tap(CircleShape) { onChange("") }.size(48.dp), Alignment.Center) {
                Glyph(Res.drawable.companion_ic_cross, 22.dp, description = stringResource(Res.string.companion_search_clear))
            }
        }
    }
}
