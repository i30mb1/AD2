package n7.ad2.hero.page.internal.info.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.squareErrorPlaceholder
import n7.ad2.core.ui.squarePlaceholder
import n7.ad2.hero.page.internal.OneLineText
import n7.ad2.hero.page.internal.info.domain.vo.VOAbilityGroup
import n7.ad2.hero.page.internal.info.domain.vo.VOAghanim
import n7.ad2.hero.page.internal.info.domain.vo.VOUpgrade
import n7.ad2.hero.page.resources.*
import n7.ad2.heroes.domain.model.Ability
import org.jetbrains.compose.resources.stringResource

/** Key of the bar entry with both Aghanim's upgrades, ability names never start with a zero char. */
internal const val AGHANIM_TAB = "\u0000aghanim"

private val MAX_ICON = 52.dp
private val MIN_ICON = 38.dp
private val WRAPPED_ICON = 44.dp

/** Abilities after the innate one in a row of a phone, when all of them do not fit in one. */
private const val WRAPPED_IN_ROW = 7
private val GAP = 6.dp
private const val INNATE_SCALE = 0.8f
private const val AGHANIM_SCALE = 1.45f
private val aghanimTabBackground = InfoColors.aghanim.copy(alpha = 0.10f)
private val aghanimTabSelected = InfoColors.aghanim.copy(alpha = 0.22f)
private val aghanimTabBorder = InfoColors.aghanim.copy(alpha = 0.45f)

/**
 * Abilities in the order the game shows them, the innate one apart, with their default keys under them, like on the
 * hero page of dota2.com. Abilities that Aghanim's Scepter or Shard changes wear its mark, and the last entry shows
 * what both items give, so nobody has to tap through every ability to find it. No ripple: the ring already shows the pick.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AbilityBar(
    groups: List<VOAbilityGroup>,
    hotkeys: Map<String, String>,
    aghanim: VOAghanim,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val changedByScepter = aghanim.scepter.filterIsInstance<VOUpgrade.Change>().mapTo(HashSet()) { it.ability.name }
    val changedByShard = aghanim.shard.filterIsInstance<VOUpgrade.Change>().mapTo(HashSet()) { it.ability.name }
    // everything in one row with the icons as large as the row allows, a hero with too many abilities wraps instead
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
    ) {
        val innate = groups.filter { it.group == VOAbilityGroup.Group.INNATE }.sumOf { it.abilities.size }
        val others = groups.sumOf { it.abilities.size } - innate
        val dividers = groups.size
        val entries = innate + others + 1
        // 2 dp spare: the sizes are rounded to pixels, without it the last entry may wrap
        val free = maxWidth - GAP * (entries + dividers - 1) - 1.dp * dividers - 2.dp
        val fitted = free / (innate * INNATE_SCALE + others + AGHANIM_SCALE)
        val isWrapped = fitted < MIN_ICON
        val icon = if (isWrapped) minOf((maxWidth - GAP * WRAPPED_IN_ROW - 2.dp) / (INNATE_SCALE + WRAPPED_IN_ROW), WRAPPED_ICON) else minOf(fitted, MAX_ICON)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(GAP),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            groups.forEachIndexed { index, group ->
                // at the end of a row it would divide nothing
                if (index > 0 && !isWrapped) GroupDivider()
                val isInnate = group.group == VOAbilityGroup.Group.INNATE
                group.abilities.forEach { ability ->
                    AbilityTab(
                        ability = ability,
                        label = if (isInnate) stringResource(Res.string.ability_innate_short) else hotkeys[ability.name].orEmpty(),
                        badge = when (ability.name) {
                            in changedByScepter -> SCEPTER_SYMBOL
                            in changedByShard -> SHARD_SYMBOL
                            else -> null
                        },
                        isRound = isInnate,
                        isSelected = ability.name == selected,
                        size = if (isInnate) icon * INNATE_SCALE else icon,
                        rowHeight = icon,
                        onClick = { onSelect(ability.name) },
                    )
                }
            }
            if (!isWrapped) GroupDivider()
            AghanimTab(isSelected = selected == AGHANIM_TAB, width = icon * AGHANIM_SCALE, height = icon, onClick = { onSelect(AGHANIM_TAB) })
        }
    }
}

@Composable
private fun GroupDivider() {
    Box(
        Modifier
            .padding(top = 6.dp)
            .size(width = 1.dp, height = 36.dp)
            .background(InfoColors.divider),
    )
}

@Composable
private fun AbilityTab(ability: Ability, label: String, badge: String?, isRound: Boolean, isSelected: Boolean, size: Dp, rowHeight: Dp, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(size)
            .selectable(selected = isSelected, interactionSource = null, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = ability.name },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // a smaller innate icon stands on the same line as the others
        Box(Modifier.height(rowHeight), contentAlignment = Alignment.Center) {
            Picture(
                source = ability.imageUrl,
                contentDescription = null,
                placeholder = squarePlaceholder(),
                error = squareErrorPlaceholder(),
                modifier = Modifier
                    .size(size)
                    .selectionRing(isSelected, isRound, AppTheme.color.primary)
                    .clip(if (isRound) CircleShape else StyleKit.tileShape),
            )
            if (badge != null) {
                Picture(
                    source = badge,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-6).dp)
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(AppTheme.color.background)
                        .padding(1.dp),
                )
            }
        }
        if (label.isNotEmpty()) TabLabel(label, size, if (isSelected) AppTheme.color.textColor else AppTheme.color.textSecondaryColor)
    }
}

@Composable
private fun AghanimTab(isSelected: Boolean, width: Dp, height: Dp, onClick: () -> Unit) {
    val shape = StyleKit.tileShape
    Column(
        modifier = Modifier
            .width(width)
            .selectable(selected = isSelected, interactionSource = null, indication = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .size(width = width, height = height)
                .clip(shape)
                .background(if (isSelected) aghanimTabSelected else aghanimTabBackground)
                .border(if (isSelected) 2.dp else 1.dp, if (isSelected) InfoColors.aghanim else aghanimTabBorder, shape),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Picture(source = SCEPTER_SYMBOL, contentDescription = null, modifier = Modifier.size(height * 0.52f).clip(RoundedCornerShape(6.dp)))
            Picture(source = SHARD_SYMBOL, contentDescription = null, modifier = Modifier.size(height * 0.52f).clip(RoundedCornerShape(6.dp)))
        }
        TabLabel(stringResource(Res.string.aghanim_tab), width, if (isSelected) AppTheme.color.textColor else InfoColors.aghanim)
    }
}

/** The word may be a little wider than its icon, [width], it takes the gaps beside it. */
@Composable
private fun TabLabel(text: String, width: Dp, color: Color) {
    OneLineText(
        text = text.uppercase(),
        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, textAlign = TextAlign.Center),
        smallest = 6.dp,
        modifier = Modifier
            .padding(top = 9.dp)
            .requiredWidth(width + GAP * 2),
    )
}

/** A ring a little outside the icon, so the picked one stands out without covering its art. */
private fun Modifier.selectionRing(isSelected: Boolean, isRound: Boolean, color: Color): Modifier = if (!isSelected) {
    this
} else {
    drawBehind {
        val gap = 3.dp.toPx()
        val stroke = 2.dp.toPx()
        val outset = gap + stroke / 2
        val radius = if (isRound) size.minDimension / 2 + outset else 12.dp.toPx() + outset
        drawRoundRect(
            color = color,
            topLeft = Offset(-outset, -outset),
            size = Size(size.width + outset * 2, size.height + outset * 2),
            cornerRadius = CornerRadius(radius),
            style = Stroke(stroke),
        )
    }
}
