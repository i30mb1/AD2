package n7.ad2.itempage.internal.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.text.NumberFormat
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.LoadingScreen
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.feature.item.page.R
import n7.ad2.itempage.internal.ItemInfoViewModel
import n7.ad2.itempage.internal.domain.vo.VOAbility
import n7.ad2.itempage.internal.domain.vo.VOBonus
import n7.ad2.itempage.internal.domain.vo.VOFact
import n7.ad2.itempage.internal.domain.vo.VOHero
import n7.ad2.itempage.internal.domain.vo.VOItemLink
import n7.ad2.itempage.internal.domain.vo.VOItemPage
import n7.ad2.itempage.internal.domain.vo.VORecipe
import n7.ad2.itempage.internal.domain.vo.VORecommendation
import n7.ad2.itempage.internal.domain.vo.VOSection
import n7.ad2.itempage.internal.domain.vo.VOSectionKind

private val headerTopColor = Color(0xFF3A3020)
private val manaColor = Color(0xFF3D7BD8)
private val itemTileWidth = 58.dp
private val itemTileHeight = 42.dp

@Composable
internal fun ItemPageScreen(
    state: ItemInfoViewModel.State,
    playingUrl: String?,
    onBackClicked: () -> Unit,
    onRetryClicked: () -> Unit,
    onItemClicked: (key: String) -> Unit,
    onHeroClicked: (name: String) -> Unit,
    onPlayClicked: (url: String) -> Unit,
) {
    when (state) {
        is ItemInfoViewModel.State.Loading -> LoadingScreen()
        is ItemInfoViewModel.State.Error -> ErrorScreen(state.error, onRetryClicked)
        is ItemInfoViewModel.State.Content -> ItemPage(state.page, playingUrl, onBackClicked, onItemClicked, onHeroClicked, onPlayClicked)
    }
}

/**
 * The picture and the price first, then what the item gives in large numbers, then how it is built and what it does.
 * Only what is one thing stays a card (an ability, the build); lists lie on the page under a marked title.
 */
@Composable
private fun ItemPage(
    page: VOItemPage,
    playingUrl: String?,
    onBackClicked: () -> Unit,
    onItemClicked: (key: String) -> Unit,
    onHeroClicked: (name: String) -> Unit,
    onPlayClicked: (url: String) -> Unit,
) {
    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    // once the header is scrolled away the cards would run under the clock, a scrim keeps the status bar readable
    val isHeaderScrolledAway by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = insetsBottom + 24.dp),
        ) {
            item(key = "header") { Header(page, onBackClicked) }
            if (page.bonuses.isNotEmpty()) item(key = "bonuses") { Bonuses(page.bonuses) }
            page.recipe?.let { recipe -> item(key = "recipe") { Recipe(recipe, page, onItemClicked) } }
            if (page.upgrades.isNotEmpty()) item(key = "upgrades") { Upgrades(page.upgrades, onItemClicked) }
            items(page.abilities, key = { "ability_${it.kind}_${it.name}" }) { ability -> AbilityCard(ability, playingUrl, onPlayClicked) }
            if (page.properties.isNotEmpty()) item(key = "properties") { Properties(page.properties) }
            if (page.recommendations.isNotEmpty()) item(key = "recommended") { Recommendations(page.recommendations, onHeroClicked) }
            items(page.sections, key = { it.kind }) { section -> Section(section) }
            if (page.related.isNotEmpty()) item(key = "related") { Related(page.related, onItemClicked) }
        }
        AnimatedVisibility(visible = isHeaderScrolledAway, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(AppTheme.color.background.copy(alpha = 0.92f)),
            )
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .clip(StyleKit.cardShape)
            .background(StyleKit.tile)
            .padding(14.dp),
    ) {
        content()
    }
}

/** A part of the page that is not a card: a marked title and the content under it. */
@Composable
private fun Part(title: String, trailing: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp)) {
        SectionTitle(title, Modifier.padding(start = 4.dp, bottom = 8.dp), trailing = trailing)
        content()
    }
}

@Composable
private fun Gold(cost: Int?, modifier: Modifier = Modifier, fontSize: Int = 15) {
    if (cost == null) return
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size((fontSize * 0.55f).dp)
                .clip(CircleShape)
                .background(StyleKit.gold),
        )
        NumberText(text = NumberFormat.getIntegerInstance().format(cost), fontSize = fontSize.sp, color = StyleKit.gold, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Header(page: VOItemPage, onBackClicked: () -> Unit) {
    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(headerTopColor, AppTheme.color.background)))
            .padding(top = insetsTop + 4.dp),
    ) {
        TileButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.desc_back),
            onClick = onBackClicked,
            modifier = Modifier.padding(start = 10.dp),
            background = Color.Black.copy(alpha = 0.35f),
        )
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = page.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.item_placeholder),
                modifier = Modifier
                    .size(width = 150.dp, height = 109.dp)
                    .shadow(12.dp, StyleKit.cardShape)
                    .clip(StyleKit.cardShape),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = page.title, fontSize = 26.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.3).sp, color = AppTheme.color.textColor)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Gold(page.cost, fontSize = 24)
                    page.boughtFrom?.let { shop -> Text(text = shop, fontSize = 13.sp, color = AppTheme.color.textSecondaryColor) }
                }
            }
        }
        page.description?.let { description ->
            Text(
                text = description,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontStyle = FontStyle.Italic,
                color = StyleKit.faint,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
            )
        }
    }
}

/** The first bonus is what the item is bought for, it is the large one; the rest is a column of numbers. */
@Composable
private fun Bonuses(bonuses: List<VOBonus>) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        bonuses.forEachIndexed { index, bonus ->
            val isLead = index == 0
            Row(modifier = Modifier.padding(top = if (index <= 1) 0.dp else 2.dp, bottom = if (isLead) 6.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                if (bonus.value.isNotEmpty()) {
                    NumberText(
                        text = bonus.value,
                        fontSize = if (isLead) 38.sp else 19.sp,
                        color = if (isLead) StyleKit.good else AppTheme.color.textColor,
                        modifier = Modifier
                            .widthIn(min = if (isLead) 0.dp else 52.dp)
                            .padding(end = 10.dp),
                    )
                }
                Text(
                    text = if (isLead) bonus.text.uppercase() else bonus.text,
                    fontSize = 14.sp,
                    fontWeight = if (isLead) FontWeight.Black else FontWeight.Normal,
                    letterSpacing = if (isLead) 0.8.sp else 0.sp,
                    color = if (isLead) AppTheme.color.textColor else AppTheme.color.textSecondaryColor,
                )
            }
        }
    }
}

@Composable
private fun ItemTile(link: VOItemLink?, cost: Int?, onClick: (() -> Unit)?, isResult: Boolean = false) {
    Column(
        modifier = Modifier
            .clip(StyleKit.chipShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (link != null) {
            AsyncImage(
                model = link.imageUrl,
                contentDescription = link.name,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.item_placeholder),
                modifier = Modifier
                    .size(itemTileWidth, itemTileHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .then(if (isResult) Modifier.border(2.dp, AppTheme.color.primary, RoundedCornerShape(8.dp)) else Modifier),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(itemTileWidth, itemTileHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppTheme.color.background),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = stringResource(R.string.item_recipe), fontSize = 10.sp, color = AppTheme.color.textSecondaryColor)
            }
        }
        Gold(cost)
    }
}

@Composable
private fun Operator(text: String) {
    Text(
        text = text,
        fontSize = 18.sp,
        color = StyleKit.faint,
        modifier = Modifier
            .height(itemTileHeight)
            .padding(top = 8.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recipe(recipe: VORecipe, page: VOItemPage, onItemClicked: (key: String) -> Unit) {
    Part(stringResource(R.string.item_build)) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StyleKit.cardShape)
                .background(StyleKit.tile)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recipe.parts.forEachIndexed { index, part ->
                if (index > 0) Operator("+")
                ItemTile(part, part.cost, onClick = { onItemClicked(part.key) })
            }
            recipe.recipeCost?.let { cost ->
                Operator("+")
                ItemTile(null, cost, onClick = null)
            }
            Operator("=")
            ItemTile(VOItemLink("", page.title, page.imageUrl, page.cost), page.cost, onClick = null, isResult = true)
        }
    }
}

/** The other items of the shop section in one row that scrolls sideways, a tap opens the item. */
@Composable
private fun Related(related: List<VOItemLink>, onItemClicked: (key: String) -> Unit) {
    Part(stringResource(R.string.item_related), trailing = related.size.toString()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(related, key = { it.key }) { link -> ItemTile(link, link.cost, onClick = { onItemClicked(link.key) }) }
        }
    }
}

/** A row per item this one builds into: the picture, the name and the price, the whole row opens it. */
@Composable
private fun Upgrades(upgrades: List<VOItemLink>, onItemClicked: (key: String) -> Unit) {
    Part(stringResource(R.string.upgrade_in), trailing = upgrades.size.toString().takeIf { upgrades.size > 1 }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StyleKit.cardShape)
                .background(StyleKit.tile),
        ) {
            upgrades.forEachIndexed { index, upgrade ->
                if (index > 0) Box(Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(1.dp).background(StyleKit.hairline))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onItemClicked(upgrade.key) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = upgrade.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.item_placeholder),
                        modifier = Modifier
                            .size(width = 72.dp, height = 52.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(text = upgrade.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor, maxLines = 2)
                        Gold(upgrade.cost, fontSize = 17)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = StyleKit.faint)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbilityCard(ability: VOAbility, playingUrl: String?, onPlayClicked: (url: String) -> Unit) {
    var areNotesOpen by rememberSaveable(ability.name) { mutableStateOf(false) }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ability.kind?.let { kind ->
                    val isPassive = kind.startsWith("Пассив", ignoreCase = true) || kind.startsWith("Passive", ignoreCase = true)
                    Text(
                        text = kind.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = if (isPassive) StyleKit.faint else StyleKit.bad,
                    )
                }
                Text(text = ability.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor)
            }
            ability.audioUrl?.let { url ->
                val isPlaying = playingUrl == url
                // the core icon set has no "stop", a cross says it as well
                TileButton(
                    icon = if (isPlaying) Icons.Default.Close else Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.desc_play_sound),
                    onClick = { onPlayClicked(url) },
                    modifier = Modifier.semantics { selected = isPlaying },
                    size = 40.dp,
                    isFilled = isPlaying,
                    background = AppTheme.color.background,
                    tint = AppTheme.color.primary,
                )
            }
        }
        if (ability.cooldown != null || ability.mana != null || ability.params.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ability.cooldown?.let { cooldown -> Pill(stringResource(R.string.item_cooldown, cooldown), dotColor = AppTheme.color.textSecondaryColor) }
                ability.mana?.let { mana -> Pill(mana, dotColor = manaColor) }
                ability.params.forEach { param -> Pill(param, dotColor = null) }
            }
        }
        ability.effects.forEach { effect ->
            Text(text = effect, fontSize = 13.sp, color = StyleKit.good, modifier = Modifier.padding(top = 8.dp))
        }
        ability.text.forEach { paragraph ->
            Text(text = paragraph, fontSize = 14.sp, lineHeight = 20.sp, color = AppTheme.color.textColor.copy(alpha = 0.87f), modifier = Modifier.padding(top = 10.dp))
        }
        Facts(ability.facts, Modifier.padding(top = 4.dp))
        if (ability.notes.isNotEmpty()) {
            Text(
                text = if (areNotesOpen) stringResource(R.string.item_hide_notes) else stringResource(R.string.item_notes, ability.notes.size),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AppTheme.color.textColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(StyleKit.tileShape)
                    .border(1.dp, if (areNotesOpen) AppTheme.color.primary else Color.White.copy(alpha = 0.14f), StyleKit.tileShape)
                    .clickable(role = Role.Button) { areNotesOpen = !areNotesOpen }
                    .padding(vertical = 11.dp),
            )
            if (areNotesOpen) Bullets(ability.notes, Modifier.padding(top = 10.dp))
        }
    }
}

/** With a dot it is a cost (cooldown, mana) and its number is in the number font, without one it is a word about the ability. */
@Composable
private fun Pill(text: String, dotColor: Color?) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AppTheme.color.background)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(
                Modifier
                    .padding(end = 6.dp)
                    .size(9.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(dotColor),
            )
            NumberText(text = text, fontSize = 16.sp)
        } else {
            Text(text = text, fontSize = 12.sp, color = AppTheme.color.textSecondaryColor)
        }
    }
}

@Composable
private fun Facts(facts: List<VOFact>, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        facts.forEachIndexed { index, fact ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(StyleKit.hairline))
            Row(modifier = Modifier.padding(vertical = 7.dp)) {
                Text(text = fact.key, fontSize = 13.sp, color = AppTheme.color.textSecondaryColor, modifier = Modifier.weight(1f))
                Text(
                    text = fact.value,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.color.textColor,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun Properties(properties: List<VOFact>) {
    Part(stringResource(R.string.properties)) { Facts(properties, Modifier.padding(horizontal = 4.dp)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recommendations(recommendations: List<VORecommendation>, onHeroClicked: (name: String) -> Unit) {
    Part(stringResource(R.string.recommended_for)) {
        recommendations.forEachIndexed { index, recommendation ->
            Text(
                text = recommendation.text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = AppTheme.color.textSecondaryColor,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = if (index == 0) 0.dp else 12.dp),
            )
            if (recommendation.heroes.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    recommendation.heroes.forEach { hero -> HeroChip(hero, onHeroClicked) }
                }
            }
        }
    }
}

@Composable
private fun HeroChip(hero: VOHero, onHeroClicked: (name: String) -> Unit) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(StyleKit.chipShape)
            .background(StyleKit.tile)
            .clickable(role = Role.Button) { onHeroClicked(hero.name) }
            .padding(start = 4.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = hero.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 38.dp, height = 26.dp)
                .clip(RoundedCornerShape(7.dp)),
        )
        Text(text = hero.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AppTheme.color.textColor, modifier = Modifier.padding(start = 7.dp))
    }
}

@Composable
private fun Section(section: VOSection) {
    var isOpen by rememberSaveable(section.kind) { mutableStateOf(false) }
    val title = when (section.kind) {
        VOSectionKind.TIPS -> R.string.tips
        VOSectionKind.ADDITIONAL -> R.string.additional_information
        VOSectionKind.LORE -> R.string.lore
        VOSectionKind.TRIVIA -> R.string.trivia
    }
    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .clip(StyleKit.tileShape)
            .background(StyleKit.tile),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { isOpen = !isOpen }
                .padding(start = 14.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle(stringResource(title), Modifier.weight(1f), trailing = section.items.size.toString())
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = AppTheme.color.textSecondaryColor,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .rotate(if (isOpen) 180f else 0f),
            )
        }
        if (isOpen) Bullets(section.items, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp))
    }
}

@Composable
private fun Bullets(lines: List<String>, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.forEach { line ->
            Row {
                Text(text = "•", fontSize = 13.sp, color = AppTheme.color.primary, modifier = Modifier.width(14.dp))
                Text(text = line, fontSize = 13.sp, lineHeight = 19.sp, color = AppTheme.color.textSecondaryColor)
            }
        }
    }
}

@Preview
@Composable
private fun ItemPagePreview() {
    val page = VOItemPage(
        title = "Black King Bar",
        imageUrl = "",
        cost = 4050,
        boughtFrom = null,
        description = "Мощный посох, наделённый силой гигантов.",
        bonuses = listOf(VOBonus("+10", "к силе"), VOBonus("+24", "к урону")),
        recipe = VORecipe(listOf(VOItemLink("mithril_hammer", "Mithril Hammer", "", 1600), VOItemLink("ogre_axe", "Ogre Axe", "", 1000)), 1450),
        upgrades = emptyList(),
        abilities = listOf(
            VOAbility(
                "Активное", "Avatar", "url", "95", "50", listOf("Применение: без цели"),
                listOf("Применяет на владельца нормальное развеивание."), listOf(VOFact("Длительность", "9/8/7 сек.")), emptyList(), listOf("Заметка"),
            ),
        ),
        properties = emptyList(),
        recommendations = listOf(VORecommendation("Героям с длинным произнесением", listOf(VOHero("Enigma", ""), VOHero("Sand King", "")))),
        sections = listOf(VOSection(VOSectionKind.TIPS, listOf("Совет"))),
    )
    AppTheme(isDarkTheme = true) {
        ItemPage(page, null, {}, {}, {}, {})
    }
}
