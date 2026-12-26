package n7.ad2.hero.page.internal.info.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.squareErrorPlaceholder
import n7.ad2.core.ui.squarePlaceholder
import n7.ad2.hero.page.internal.info.domain.vo.VOAbilityTalent
import n7.ad2.hero.page.resources.*
import n7.ad2.heroes.domain.model.Ability
import n7.ad2.heroes.domain.model.PatchChange
import n7.ad2.heroes.domain.model.PatchNote
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val footerBackground = Color(0x0FFFFFFF)
private val talentColor = InfoColors.pure

/**
 * The picked ability as the game's tooltip draws it: what it is, what it does, its numbers and the talents that change
 * it, with the costs in the footer. Notes, wiki details and patch history are long, they open under the card.
 */
@Composable
internal fun AbilityPanel(ability: Ability, talents: List<VOAbilityTalent>, changes: List<Pair<PatchChange, List<PatchNote>>>) {
    Column {
        Column(
            Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .clip(StyleKit.cardShape)
                .background(StyleKit.tile),
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AbilityImage(ability, 52)
                HSpace(12.dp)
                Column {
                    Text(ability.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor)
                    VSpace(7.dp)
                    AbilityTypeLine(ability, showKind = true)
                }
            }
            Column(
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AbilityBody(ability)
                // what the items give is said here too: the mark on the icon alone sends people to another tab
                ability.scepter?.let { UpgradeNote(SCEPTER_SYMBOL, stringResource(Res.string.aghanim_scepter), it, ability.params.mapNotNull { param -> param.scepter?.let { param.label to it } }) }
                ability.shard?.let { UpgradeNote(SHARD_SYMBOL, stringResource(Res.string.aghanim_shard), it, ability.params.mapNotNull { param -> param.shard?.let { param.label to it } }) }
                talents.forEach { talent -> TalentLine(talent) }
            }
            AbilityCosts(ability, Modifier.background(footerBackground))
        }
        AbilityExtras(ability, changes)
    }
}

@Composable
internal fun AbilityImage(ability: Ability, size: Int) {
    Picture(
        source = ability.imageUrl,
        contentDescription = null,
        placeholder = squarePlaceholder(),
        error = squareErrorPlaceholder(),
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 5).dp)),
    )
}

/** "Ultimate · Unit target · physical damage": the kind only where it matters, the damage in its game color. */
@Composable
internal fun AbilityTypeLine(ability: Ability, showKind: Boolean) {
    val parts = buildList {
        if (showKind) ability.kind.label?.let { add(stringResource(it)) }
        ability.behavior.forEach { add(stringResource(it.label)) }
    }
    val damageType = ability.damageType
    val damage = damageType?.let { stringResource(Res.string.ability_damage_of_type, stringResource(it.label).lowercase()) }
    if (parts.isEmpty() && damage == null) return
    Text(
        text = buildAnnotatedString {
            append(parts.joinToString(" · "))
            if (damageType != null && damage != null) {
                if (parts.isNotEmpty()) append(" · ")
                withStyle(SpanStyle(color = damageType.color)) { append(damage) }
            }
        },
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = AppTheme.color.textSecondaryColor,
    )
}

/** Description, properties and numbers of an ability, the same in its card and among Aghanim's upgrades. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AbilityBody(ability: Ability) {
    if (ability.description.isNotEmpty()) {
        RichText(ability.description, style = AppTheme.style.H5.copy(fontSize = 13.5.sp), color = AppTheme.color.textColor)
    }
    val properties = buildList {
        ability.targetTeam?.let { add(stringResource(Res.string.ability_affects) to stringResource(it.label)) }
        ability.spellImmunity?.let { add(stringResource(Res.string.ability_spell_immunity) to stringResource(it.label)) }
        ability.dispellable?.let { add(stringResource(Res.string.ability_dispellable) to stringResource(it.label)) }
    }
    if (properties.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            properties.forEach { (label, value) ->
                Text(
                    text = buildAnnotatedString {
                        append("$label: ")
                        withStyle(SpanStyle(color = AppTheme.color.textColor, fontWeight = FontWeight.Bold)) { append(value) }
                    },
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = AppTheme.color.textSecondaryColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                )
            }
        }
    }
    // a line per number: the values by level, and the bonus of a talent in the talents' gold next to them
    val values = buildList {
        ability.params.forEach { param -> param.value?.let { add(Triple(param.label, it, param.talent)) } }
        ability.castRange?.let { add(Triple(stringResource(Res.string.ability_cast_range), it, null)) }
        ability.castPoint?.let { add(Triple(stringResource(Res.string.ability_cast_point), it, null)) }
        ability.channelTime?.let { add(Triple(stringResource(Res.string.ability_channel_time), it, null)) }
        ability.duration?.let { add(Triple(stringResource(Res.string.ability_duration), it, null)) }
    }
    if (values.isNotEmpty()) {
        Column {
            values.forEachIndexed { index, (label, value, talent) ->
                if (index > 0) InfoDivider()
                ValueLine(label, value, talent)
            }
        }
    }
}

/** Labels of the datafeed come in capitals, here they are sentences: "МИН. УРОН" reads as "Мин. урон". */
@Composable
private fun ValueLine(label: String, value: String, talent: String?) {
    LabelLine(
        label = label.lowercase().replaceFirstChar { it.uppercase() },
        style = AppTheme.style.body.copy(fontSize = 12.5.sp),
        modifier = Modifier
            .heightIn(min = 30.dp)
            .padding(vertical = 3.dp),
    ) {
        Text(
            text = buildAnnotatedString {
                value.split("/").forEachIndexed { index, part ->
                    if (index > 0) withStyle(SpanStyle(color = StyleKit.faint)) { append(" / ") }
                    append(part)
                }
            },
            style = TextStyle(fontFamily = StyleKit.numberFont, fontSize = 18.sp),
            color = AppTheme.color.textColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (talent != null) {
            HSpace(8.dp)
            NumberText(talent, fontSize = 16.sp, color = talentColor)
        }
    }
}

/** A name on the left and its [value] on the right. The value goes to a line of its own only when a word of the name would be broken beside it. */
@Composable
internal fun LabelLine(label: String, style: TextStyle, modifier: Modifier = Modifier, value: @Composable RowScope.() -> Unit) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
        RichText(
            text = label,
            style = style,
            color = AppTheme.color.textSecondaryColor,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, content = value)
    }
}

/** What Aghanim's Scepter or Shard does to the ability, in the items' blue. */
@Composable
private fun UpgradeNote(symbol: String, title: String, text: String, values: List<Pair<String, String>>) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(InfoColors.aghanim.copy(alpha = 0.10f))
            .border(1.dp, InfoColors.aghanim.copy(alpha = 0.28f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Picture(source = symbol, contentDescription = null, modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)))
            HSpace(8.dp)
            Caption(title, color = InfoColors.aghanim)
        }
        RichText(text, style = AppTheme.style.H5.copy(fontSize = 13.sp), color = AppTheme.color.textColor)
        values.forEach { (label, value) ->
            LabelLine(label.lowercase().replaceFirstChar { it.uppercase() }, AppTheme.style.body) { NumberText(value, fontSize = 17.sp) }
        }
    }
}

@Composable
private fun TalentLine(talent: VOAbilityTalent) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                // the digits grow with the font of the phone
                .size(24.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
                .border(1.5.dp, talentColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            NumberText(talent.level.toString(), fontSize = 15.sp, color = talentColor)
        }
        HSpace(8.dp)
        Text(talent.text, fontSize = 13.sp, lineHeight = 18.sp, color = talentColor)
    }
}

/** Cooldown, mana and the other costs, each with the game's color, in one line when they fit. */
@Composable
internal fun AbilityCosts(ability: Ability, modifier: Modifier = Modifier) {
    val costs = buildList {
        ability.mana?.let { add(Cost(Res.string.ability_mana, it, InfoColors.mana)) }
        ability.healthCost?.let { add(Cost(Res.string.ability_health_cost, it, InfoColors.health)) }
        ability.goldCost?.let { add(Cost(Res.string.ability_gold_cost, it, InfoColors.pure)) }
    }
    if (ability.cooldown == null && costs.isEmpty()) return
    val cooldownLabel = stringResource(Res.string.ability_cooldown)
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ability.cooldown?.let { cooldown ->
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$cooldownLabel $cooldown" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // the vector is a full-color game icon, a tint would flatten it
                Image(painterResource(Res.drawable.cooldown), contentDescription = null, modifier = Modifier.size(13.dp).clip(RoundedCornerShape(2.dp)))
                HSpace(7.dp)
                NumberText(cooldown.replace("/", " / "), fontSize = 19.sp)
            }
        }
        costs.forEach { cost ->
            val label = stringResource(cost.label)
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$label ${cost.value}" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(cost.color),
                )
                HSpace(7.dp)
                NumberText(cost.value.replace("/", " / "), fontSize = 19.sp)
            }
        }
    }
}

private class Cost(val label: StringResource, val value: String, val color: Color)

/** New content fades in while the old one fades out, and the height follows smoothly: nothing jumps on the screen. */
internal fun <S> AnimatedContentTransitionScope<S>.revealTransition(): ContentTransform =
    fadeIn(tween(durationMillis = 220, delayMillis = 60)) togetherWith fadeOut(tween(durationMillis = 120)) using
        SizeTransform(clip = true) { _, _ -> tween(durationMillis = 280, easing = FastOutSlowInEasing) }

private enum class Extra { NOTES, WIKI, CHANGES }

/** Long reference parts of an ability: each button opens its part under the buttons, a second tap closes it. */
@Composable
private fun AbilityExtras(ability: Ability, changes: List<Pair<PatchChange, List<PatchNote>>>) {
    val available = buildList {
        if (ability.notes.isNotEmpty()) add(Triple(Extra.NOTES, Res.string.hero_fragment_notes, ability.notes.size))
        if (ability.wikiNotes.isNotEmpty()) add(Triple(Extra.WIKI, Res.string.info_wiki_short, ability.wikiNotes.size))
        if (changes.isNotEmpty()) add(Triple(Extra.CHANGES, Res.string.info_patches_short, changes.size))
    }
    if (available.isEmpty()) return
    var opened by rememberSaveable(ability.name) { mutableStateOf<Extra?>(null) }
    Row(
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 8.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        available.forEach { (extra, title, count) ->
            val isOpen = opened == extra
            val shape = StyleKit.tileShape
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(shape)
                    .background(if (isOpen) AppTheme.color.primary.copy(alpha = 0.10f) else Color.Transparent)
                    .border(if (isOpen) 1.5.dp else 1.dp, if (isOpen) AppTheme.color.primary else Color.White.copy(alpha = 0.14f), shape)
                    .clickable(role = Role.Button) { opened = if (isOpen) null else extra },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = buildAnnotatedString {
                        append(stringResource(title))
                        append("  ")
                        withStyle(SpanStyle(color = AppTheme.color.textSecondaryColor)) { append(count.toString()) }
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppTheme.color.textColor,
                )
            }
        }
    }
    AnimatedContent(
        targetState = opened,
        transitionSpec = { revealTransition() },
        label = "ability extras",
    ) { extra ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (extra == null) 0.dp else 8.dp),
        ) {
            when (extra) {
                Extra.NOTES -> ability.notes.forEach { BulletText(it) }
                Extra.WIKI -> AbilityWikiNotes(ability.wikiNotes, ability.isWikiVerified)
                Extra.CHANGES -> AbilityChanges(changes)
                null -> Unit
            }
        }
    }
}
