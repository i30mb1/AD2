package n7.ad2.itempage.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.Icon
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.core.ui.compose.view.LoadingScreen
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.PatchLine
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.core.ui.compose.view.WholeWords
import n7.ad2.core.ui.goldText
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
import n7.ad2.itempage.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val headerTopColor = Color(0xFF3A3020)
private val manaColor = Color(0xFF3D7BD8)
private val bonusNumberSize = 19.sp
private val itemTileWidth = 58.dp
private val itemTileHeight = 42.dp

/** Longer lines are hard to read, and a value is too far from its name. */
private val widestPage = 720.dp

/** What the parts of the page leave at the left and at the right: the camera of a phone on its side, the free room of a wide screen. */
private data class Sides(val start: Dp, val end: Dp)

@Composable
private fun sides(screenWidth: Dp): Sides {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val start = insets.calculateStartPadding(direction)
    val end = insets.calculateEndPadding(direction)
    val free = ((screenWidth - start - end - widestPage) / 2).coerceAtLeast(0.dp)
    return Sides(start + free, end + free)
}

private fun Modifier.padding(sides: Sides) = padding(start = sides.start, end = sides.end)

@Composable
internal fun ItemPageScreen(
    state: ItemInfoViewModel.State,
    playingUrl: String?,
    onBackClicked: () -> Unit,
    onRetryClicked: () -> Unit,
    onItemClicked: (key: String) -> Unit,
    onHeroClicked: (name: String) -> Unit,
    onPlayClicked: (url: String) -> Unit,
    changedIn: String? = null,
    onPatchClicked: (version: String) -> Unit = {},
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val sides = sides(maxWidth)
    when (state) {
        is ItemInfoViewModel.State.Loading -> WithBack(sides, onBackClicked) { LoadingScreen() }
        is ItemInfoViewModel.State.Error -> WithBack(sides, onBackClicked) { ErrorScreen(state.error, onRetryClicked) }
        is ItemInfoViewModel.State.Content -> ItemPage(state.page, sides, playingUrl, onBackClicked, onItemClicked, onHeroClicked, onPlayClicked, changedIn, onPatchClicked)
    }
}

/** The button is where the header of the page has it. */
@Composable
private fun WithBack(sides: Sides, onBackClicked: () -> Unit, content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().padding(sides)) {
    content()
    BackButton(onBackClicked, Modifier.statusBarsPadding().padding(start = 12.dp, top = 4.dp))
}

@Composable
private fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) = TileButton(
    icon = Icons.AutoMirrored.Filled.ArrowBack,
    contentDescription = stringResource(Res.string.desc_back),
    onClick = onClick,
    modifier = modifier,
    background = Color.Black.copy(alpha = 0.35f),
)

/**
 * The picture and the price first, then what the item gives in large numbers, then how it is built and what it does.
 * Only what is one thing stays a card (an ability, the build); lists lie on the page under a marked title.
 */
@Composable
private fun ItemPage(
    page: VOItemPage,
    sides: Sides,
    playingUrl: String?,
    onBackClicked: () -> Unit,
    onItemClicked: (key: String) -> Unit,
    onHeroClicked: (name: String) -> Unit,
    onPlayClicked: (url: String) -> Unit,
    changedIn: String?,
    onPatchClicked: (version: String) -> Unit,
) {
    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    // the back button begins this close to the clock, it is the first to run under it
    val headerGap = with(LocalDensity.current) { 4.dp.roundToPx() }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = insetsBottom + 24.dp),
        ) {
            // the header and the related items reach the edges of the screen, the rest stands between the sides
            item(key = "header") { Header(page, sides, onBackClicked) }
            if (changedIn != null) part("patch", sides) { PatchLine(changedIn, onClick = { onPatchClicked(changedIn) }, Modifier.padding(horizontal = 12.dp)) }
            if (page.bonuses.isNotEmpty()) part("bonuses", sides) { Bonuses(page.bonuses) }
            page.recipe?.let { recipe -> part("recipe", sides) { Recipe(recipe, page, onItemClicked) } }
            if (page.upgrades.isNotEmpty()) part("upgrades", sides) { Upgrades(page.upgrades, onItemClicked) }
            page.abilities.forEach { ability -> part("ability_${ability.kind}_${ability.name}", sides) { AbilityCard(ability, playingUrl, onPlayClicked) } }
            if (page.properties.isNotEmpty()) part("properties", sides) { Properties(page.properties) }
            if (page.recommendations.isNotEmpty()) part("recommended", sides) { Recommendations(page.recommendations, onHeroClicked) }
            page.sections.forEach { section -> part(section.kind, sides) { Section(section) } }
            if (page.related.isNotEmpty()) item(key = "related") { Related(page.related, sides, onItemClicked) }
        }
        StatusBarScrim({ listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > headerGap })
    }
}

private fun LazyListScope.part(key: Any, sides: Sides, content: @Composable () -> Unit) = item(key) { Box(Modifier.padding(sides)) { content() } }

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
        SectionTitle(title, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp), trailing = trailing)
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
        NumberText(text = goldText(cost), fontSize = fontSize.sp, color = StyleKit.gold, modifier = Modifier.padding(start = 4.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(page: VOItemPage, sides: Sides, onBackClicked: () -> Unit) {
    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(headerTopColor, AppTheme.color.background)))
            .padding(sides)
            .padding(top = insetsTop + 4.dp),
    ) {
        BackButton(onBackClicked, Modifier.padding(start = 12.dp))
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Picture(
                source = page.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(Res.drawable.item_placeholder),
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
                BasicText(
                    text = page.title,
                    style = LocalTextStyle.current.copy(fontSize = 26.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.3).sp, color = AppTheme.color.textColor),
                    autoSize = WholeWords(26.sp),
                )
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
    val numbersWidth = numbersWidth(bonuses.drop(1))
    Column(Modifier.padding(horizontal = 16.dp)) {
        bonuses.forEachIndexed { index, bonus ->
            val isLead = index == 0
            Row(modifier = Modifier.padding(top = if (index <= 1) 0.dp else 2.dp, bottom = if (isLead) 6.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                if (bonus.value.isNotEmpty()) {
                    NumberText(
                        text = bonus.value,
                        fontSize = if (isLead) 38.sp else bonusNumberSize,
                        color = if (isLead) StyleKit.good else AppTheme.color.textColor,
                        modifier = Modifier
                            .then(if (isLead) Modifier else Modifier.width(numbersWidth))
                            .padding(end = 10.dp),
                    )
                }
                BasicText(
                    text = if (isLead) bonus.text.uppercase() else bonus.text,
                    style = LocalTextStyle.current.copy(
                        fontSize = 14.sp,
                        fontWeight = if (isLead) FontWeight.Black else FontWeight.Normal,
                        letterSpacing = if (isLead) 0.8.sp else 0.sp,
                        color = if (isLead) AppTheme.color.textColor else AppTheme.color.textSecondaryColor,
                    ),
                    autoSize = WholeWords(14.sp),
                )
            }
        }
    }
}

/** The column of the numbers is as wide as the widest of them, so the texts beside them begin at one line. */
@Composable
private fun numbersWidth(bonuses: List<VOBonus>): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val font = StyleKit.numberFont
    return remember(bonuses, measurer, density, font) {
        val style = TextStyle(fontFamily = font, fontSize = bonusNumberSize, lineHeight = bonusNumberSize)
        val widest = bonuses.maxOfOrNull { measurer.measure(it.value, style, maxLines = 1).size.width } ?: 0
        maxOf(with(density) { widest.toDp() } + 10.dp, 52.dp)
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
            Picture(
                source = link.imageUrl,
                contentDescription = link.name,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(Res.drawable.item_placeholder),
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
                // with large letters a smaller word is better than a half of it
                BasicText(
                    text = stringResource(Res.string.item_recipe),
                    style = LocalTextStyle.current.copy(color = AppTheme.color.textSecondaryColor, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified),
                    maxLines = 1,
                    autoSize = FittingLetters(smallest = 5.sp, largest = 10.sp),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        Gold(cost)
    }
}

/** The [sign] goes to the next line together with its [tile] and stands at the middle of the picture, not of the price under it. */
@Composable
private fun AfterSign(sign: String, tile: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.height(itemTileHeight), contentAlignment = Alignment.Center) {
            Text(text = sign, fontSize = 18.sp, lineHeight = 18.sp, letterSpacing = 0.sp, color = StyleKit.faint)
        }
        tile()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recipe(recipe: VORecipe, page: VOItemPage, onItemClicked: (key: String) -> Unit) {
    Part(stringResource(Res.string.item_build)) {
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
                val tile = @Composable { ItemTile(part, part.cost, onClick = { onItemClicked(part.key) }) }
                if (index > 0) AfterSign("+", tile) else tile()
            }
            recipe.recipeCost?.let { cost -> AfterSign("+") { ItemTile(null, cost, onClick = null) } }
            AfterSign("=") { ItemTile(VOItemLink("", page.title, page.imageUrl, page.cost), page.cost, onClick = null, isResult = true) }
        }
    }
}

/** The other items of the shop section in one row that scrolls sideways, a tap opens the item. */
@Composable
private fun Related(related: List<VOItemLink>, sides: Sides, onItemClicked: (key: String) -> Unit) {
    Column(Modifier.padding(top = 10.dp)) {
        SectionTitle(stringResource(Res.string.item_related), Modifier.padding(sides).padding(start = 16.dp, end = 16.dp, bottom = 8.dp), trailing = related.size.toString())
        LazyRow(
            contentPadding = PaddingValues(start = sides.start + 12.dp, end = sides.end + 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(related, key = { it.key }) { link -> ItemTile(link, link.cost, onClick = { onItemClicked(link.key) }) }
        }
    }
}

/** A row per item this one builds into: the picture, the name and the price, the whole row opens it. */
@Composable
private fun Upgrades(upgrades: List<VOItemLink>, onItemClicked: (key: String) -> Unit) {
    Part(stringResource(Res.string.upgrade_in), trailing = upgrades.size.toString().takeIf { upgrades.size > 1 }) {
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
                    Picture(
                        source = upgrade.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(Res.drawable.item_placeholder),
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
                    contentDescription = stringResource(Res.string.desc_play_sound),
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
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                ability.cooldown?.let { cooldown -> Pill(stringResource(Res.string.item_cooldown, cooldown), dotColor = AppTheme.color.textSecondaryColor) }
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
                text = if (areNotesOpen) stringResource(Res.string.item_hide_notes) else stringResource(Res.string.item_notes, ability.notes.size),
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
            .padding(horizontal = 8.dp, vertical = 8.dp),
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
            // the number font has no Cyrillic: the unit of the usual font at the size of the digits looks like one of them
            val unitStart = text.indexOfLast { it.isDigit() } + 1
            Text(
                text = buildAnnotatedString {
                    append(text.take(unitStart))
                    withStyle(SpanStyle(fontFamily = FontFamily.Default, fontSize = 12.sp)) { append(text.drop(unitStart)) }
                },
                style = TextStyle(fontFamily = StyleKit.numberFont, fontSize = 16.sp, lineHeight = 16.sp),
                color = AppTheme.color.textColor,
            )
        } else {
            Text(text = text, fontSize = 12.sp, lineHeight = 16.sp, color = AppTheme.color.textSecondaryColor)
        }
    }
}

@Composable
private fun Facts(facts: List<VOFact>, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        facts.forEachIndexed { index, fact ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(StyleKit.hairline))
            Row(modifier = Modifier.padding(vertical = 10.dp)) {
                Text(text = fact.key, fontSize = 13.sp, lineHeight = 18.sp, color = AppTheme.color.textSecondaryColor, modifier = Modifier.weight(1f))
                Text(
                    text = fact.value,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.color.textColor,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        // a long value does not squeeze its name into a narrow column
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth * 6 / 10))
                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                        }
                        .padding(start = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun Properties(properties: List<VOFact>) {
    Part(stringResource(Res.string.properties)) { Facts(properties, Modifier.padding(horizontal = 4.dp)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recommendations(recommendations: List<VORecommendation>, onHeroClicked: (name: String) -> Unit) {
    Part(stringResource(Res.string.recommended_for)) {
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
            .heightIn(min = 34.dp)
            .clip(StyleKit.chipShape)
            .background(StyleKit.tile)
            .clickable(role = Role.Button) { onHeroClicked(hero.name) }
            .padding(start = 4.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Picture(
            source = hero.imageUrl,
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
        VOSectionKind.TIPS -> Res.string.tips
        VOSectionKind.ADDITIONAL -> Res.string.additional_information
        VOSectionKind.LORE -> Res.string.lore
        VOSectionKind.TRIVIA -> Res.string.trivia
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
