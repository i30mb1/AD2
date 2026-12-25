package n7.ad2.hero.page.internal.info.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.hero.page.internal.info.domain.vo.STAT_LEVELS
import n7.ad2.hero.page.internal.info.domain.vo.statsAt
import n7.ad2.hero.page.resources.*
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.HeroRole
import n7.ad2.heroes.domain.model.HeroStats
import org.jetbrains.compose.resources.stringResource

private val healthBar = Color(0xFF1E7A3C)
private val healthBarEnd = Color(0xFF2FA457)
private val healthText = Color(0xFFE8F5E9)
private val manaBar = Color(0xFF1F56B8)
private val manaBarEnd = Color(0xFF3B7BE8)
private val manaText = Color(0xFFE3F2FD)
private val emptyDot = Color(0x24FFFFFF)
private const val MAX_ROLE_LEVEL = 3

/**
 * The hero in numbers, the way the game's hero page shows them: health and mana bars, the other stats as a table and
 * the roles. The numbers follow the picked [level], people compare how heroes grow, not only how they start.
 */
@Composable
internal fun HeroNumbersCard(description: HeroDescription, level: Int, onLevelChange: (Int) -> Unit) {
    val stats = remember(description, level) { description.statsAt(level) }
    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // no card around the numbers: the bars and the table are the shape of this block
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = description.short,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                color = AppTheme.color.textColor.copy(alpha = 0.86f),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp, end = 10.dp),
            )
            Caption(stringResource(Res.string.info_hero_level), Modifier.padding(end = 8.dp))
            LevelPicker(level, onLevelChange)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ResourceBar(stringResource(Res.string.stat_health), stats.health, stats.healthRegen, healthBar, healthBarEnd, healthText, Modifier.weight(1f))
            ResourceBar(stringResource(Res.string.stat_mana), stats.mana, stats.manaRegen, manaBar, manaBarEnd, manaText, Modifier.weight(1f))
        }
        StatsTable(stats, description.attackType)
        if (description.roles.isNotEmpty()) Roles(description.roles)
    }
}

@Composable
private fun LevelPicker(level: Int, onLevelChange: (Int) -> Unit) {
    Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        STAT_LEVELS.forEach { option ->
            val isSelected = option == level
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) AppTheme.color.primary else StyleKit.tile)
                    .selectable(selected = isSelected, interactionSource = null, indication = null, role = Role.RadioButton) { onLevelChange(option) },
                contentAlignment = Alignment.Center,
            ) {
                NumberText(option.toString(), fontSize = 18.sp, color = if (isSelected) Color.White else AppTheme.color.textSecondaryColor)
            }
        }
    }
}

/** Health or mana as the game's bar: the amount on the left, the regeneration on the right. */
@Composable
private fun ResourceBar(label: String, value: Double, regen: Double, color: Color, lighter: Color, textColor: Color, modifier: Modifier) {
    val amount = floor(value).toInt().toString()
    val regenText = stringResource(Res.string.stat_regen, regen.format())
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(StyleKit.tileShape)
            .background(Brush.horizontalGradient(listOf(color, lighter)))
            .clearAndSetSemantics { contentDescription = "$label $amount, $regenText" }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NumberText(amount, fontSize = 26.sp, color = Color.White, modifier = Modifier.weight(1f))
        NumberText(regenText, fontSize = 16.sp, color = textColor)
    }
}

@Composable
private fun StatsTable(stats: HeroStats, attackType: AttackType) {
    val rows = buildList {
        add(Res.string.stat_damage to "${floor(stats.damageMin).toInt()}–${floor(stats.damageMax).toInt()}")
        add(Res.string.stat_armor to stats.armor.format(1))
        add(Res.string.stat_attack_rate to stats.attackRate.format())
        add(Res.string.stat_magic_resist to "${stats.magicResist.format(1)}%")
        add(Res.string.stat_attack_range to stats.attackRange.format())
        add(Res.string.stat_move_speed to stats.moveSpeed.format())
        if (attackType == AttackType.RANGED && stats.projectileSpeed > 0) add(Res.string.stat_projectile_speed to stats.projectileSpeed.format())
        add(Res.string.stat_turn_rate to stats.turnRate.format())
        add(Res.string.stat_vision to "${stats.visionDay.format()}/${stats.visionNight.format()}")
    }
    Column(Modifier.padding(horizontal = 4.dp)) {
        rows.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                pair.forEach { (label, value) -> StatLine(stringResource(label), value, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, modifier: Modifier) {
    Row(
        modifier = modifier
            .height(30.dp)
            .drawBehind { drawLine(StyleKit.hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = AppTheme.color.textSecondaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        HSpace(8.dp)
        NumberText(value, fontSize = 19.sp)
    }
}

/** Every role with its strength as three bars, the strongest first: a row of gauges instead of chips with dots. */
@Composable
private fun Roles(roles: List<HeroRole>) {
    val rolesLabel = stringResource(Res.string.info_roles)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 2.dp)
            .semantics { contentDescription = rolesLabel },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        roles.sortedByDescending { it.level }.forEach { role ->
            val name = stringResource(role.role.label)
            Column(
                Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = "$name ${role.level}/$MAX_ROLE_LEVEL" },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(MAX_ROLE_LEVEL) { index ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (index < role.level) AppTheme.color.primary else emptyDot),
                        )
                    }
                }
                Text(name, fontSize = 11.sp, color = AppTheme.color.textColor.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
}
