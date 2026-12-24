package n7.ad2.companion.internal.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.Item
import n7.ad2.companion.engine.LateGame
import n7.ad2.companion.engine.Part
import n7.ad2.companion.engine.Plate
import n7.ad2.companion.engine.StartItem
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** @param against Valve name of an item -> the enemy it is bought against */
@Composable
internal fun LivePlate(
    plate: Plate,
    against: Map<String, Hero>,
    actions: LiveTaps?,
    modifier: Modifier = Modifier,
    minHeight: Dp = PLATE_HEIGHT,
) {
    when (plate) {
        is Plate.Goal -> GoalPlate(plate, against[plate.item.valve], actions?.onOpen, modifier, minHeight)
        is Plate.Question -> QuestionPlate(plate, actions, modifier, minHeight)
        is Plate.Start -> StartPlate(plate, modifier)
        is Plate.SaveForBuyback -> BuybackPlate(plate.missingGold, modifier)
    }
}

@Composable
private fun GoalPlate(goal: Plate.Goal, enemy: Hero?, onOpen: (() -> Unit)?, modifier: Modifier, minHeight: Dp) {
    val isEnough = goal.missingGold == 0
    val late = goal.late
    val cooldown = late?.cooldown
    val saving = late?.saving?.takeIf { cooldown == null && it > 0 }
    val ink = if (goal.isReady) Palette.dark else Palette.ink
    val quietInk = if (goal.isReady) Palette.darkDim else Palette.dim
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.tap(plateShape, stringResource(Res.string.companion_pick_title), onClick = onOpen) else Modifier)
            .plate(goal.isReady)
            .heightIn(min = minHeight)
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val label = when {
                    goal.isBought -> stringResource(Res.string.companion_bought_all)
                    saving != null -> stringResource(Res.string.companion_save_buyback)
                    isEnough -> stringResource(Res.string.companion_enough)
                    goal.buy == null -> stringResource(Res.string.companion_until_recipe)
                    else -> stringResource(Res.string.companion_until_item, itemName(goal.buy))
                }
                Body(label, 22, Modifier.weight(1f), ink, FontWeight.Medium, maxLines = 1)
                if (onOpen != null) Glyph(Res.drawable.companion_ic_next, 24.dp, Modifier.offset(5.dp), quietInk)
            }
            if (isEnough) BigName(itemName(goal.buy), Modifier.padding(top = 12.dp), ink) else MissingGold(saving ?: goal.missingGold)
            val note = when {
                // the number counts only the gold above the buyback: that is said first
                late != null && saving != null -> stringResource(late.why.text)
                late != null && cooldown == null && !isEnough -> stringResource(Res.string.companion_buyback_kept)
                goal.isSecretShop -> stringResource(Res.string.companion_secret_shop)
                cooldown != null -> stringResource(Res.string.companion_buyback_cooldown, clockText(cooldown).text)
                late != null -> stringResource(Res.string.companion_buyback_left)
                goal.buy == null -> stringResource(Res.string.companion_for_item, goal.item.name)
                enemy != null && !goal.isBought -> stringResource(Res.string.companion_goal_against, goal.item.name, enemy.name)
                else -> null
            }
            if (note != null) Body(note, 20, color = quietInk, weight = FontWeight.Medium, maxLines = 2)
        }
        Chain(goal, Modifier.padding(top = 4.dp))
    }
}

private val LateGame.text: StringResource
    get() = when (this) {
        LateGame.CLOCK -> Res.string.companion_late_clock
        LateGame.OWN_BARRACKS -> Res.string.companion_late_own
        LateGame.ENEMY_BARRACKS -> Res.string.companion_late_enemy
    }

@Composable
private fun MissingGold(gold: Int) {
    // the digits have air above them, it is not needed under the line with the name
    BoxWithConstraints(Modifier.offset(y = (-7).dp)) {
        val text = goldText(gold)
        val unit = stringResource(Res.string.companion_gold)
        val size = fittingSize(text, if (text.length < 4) listOf(116, 100, 84) else listOf(100, 84, 72), maxWidth - fittingWidth(unit))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Number(text, size, Modifier.alignByBaseline().offset((-3).dp), Palette.gold, lineHeight = 88)
            Number(unit, GOLD_SIZE, Modifier.alignByBaseline(), Palette.gold)
        }
    }
}

/** Room for the word after the number: about half of the size for every letter. */
private fun fittingWidth(unit: String): Dp = (unit.length * GOLD_SIZE * .56f).dp + 10.dp

/** One line as long as it can be read from a distance, then two smaller ones. */
@Composable
private fun BigName(name: String, modifier: Modifier, color: Color) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val size = fittingSize(name, listOf(62, 49, NAME_TWO_LINES), maxWidth)
        BasicText(name, style = numberStyle(size, color, lineHeight = size + 1), maxLines = if (size == NAME_TWO_LINES) 2 else 1)
    }
}

/**
 * The parts with the line of gold under them and the whole item at the end.
 * The longer a part takes to earn, the wider its piece of the line.
 */
@Composable
private fun Chain(goal: Plate.Goal, modifier: Modifier = Modifier) {
    val isSmall = goal.parts.size > 3
    val gap = if (isSmall) 9.dp else 5.dp
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val pictures = goal.parts.indices.map { if (it == goal.next) (if (isSmall) 60.dp else 72.dp) else (if (isSmall) 44.dp else 50.dp) }
            val room = maxWidth - gap * (goal.parts.size - 1).coerceAtLeast(0)
            val wanted = pictures.fold(0.dp) { sum, width -> sum + width }
            val squeeze = if (wanted > room) room / wanted else 1f
            val spare = (room - wanted).coerceAtLeast(0.dp)
            val total = goal.parts.sumOf { it.cost }.coerceAtLeast(1)
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
                if (goal.parts.isEmpty()) Segment(goal.progress, hotLook(goal), Modifier.weight(1f))
                goal.parts.forEachIndexed { i, part ->
                    val width = pictures[i] * squeeze
                    Column(Modifier.width(width + spare * (part.cost.toFloat() / total)), Arrangement.spacedBy(12.dp)) {
                        ChainPart(goal, part, i == goal.next, width)
                    }
                }
            }
        }
        val ink = if (goal.isReady) Palette.dark else Palette.dim
        Glyph(Res.drawable.companion_ic_next, 16.dp, Modifier.padding(start = if (isSmall) 3.dp else 6.dp, end = 3.dp, bottom = 33.dp), ink)
        ItemPicture(goal.item, 64.dp, Modifier.padding(bottom = 18.dp), ring = if (goal.isReady) Palette.dark else Palette.gold, description = goal.item.name)
    }
}

@Composable
private fun ChainPart(goal: Plate.Goal, part: Part, isNext: Boolean, width: Dp) {
    // the gold is enough for everything that is left: all the rest is bought together
    val isPaid = part.isOwned || goal.missingGold == 0 && goal.buy?.valve == goal.item.valve
    ItemPicture(
        item = part.item,
        width = width,
        isOwned = part.isOwned,
        isLater = !isPaid && !isNext && !goal.isReady,
        description = itemName(part.item),
    )
    val share = when {
        isPaid -> 1f
        isNext -> goal.progress
        else -> 0f
    }
    Segment(share, if (isNext && !part.isOwned || goal.isReady) hotLook(goal) else SegmentLook.QUIET)
}

private fun hotLook(goal: Plate.Goal) = if (goal.isReady) SegmentLook.ON_GOLD else SegmentLook.HOT

@Composable
private fun StartPlate(start: Plate.Start, modifier: Modifier) {
    Column(modifier.fillMaxWidth().plate().padding(20.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Heading(stringResource(Res.string.companion_start), 30, Modifier.alignByBaseline())
            Row(Modifier.alignByBaseline(), Arrangement.spacedBy(5.dp)) {
                Number(goldText(start.cost), 26, Modifier.alignByBaseline(), Palette.gold)
                Number(stringResource(Res.string.companion_gold), 18, Modifier.alignByBaseline(), Palette.gold)
            }
        }
        start.items.chunked(START_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { StartPart(it, Modifier.weight(1f)) }
                repeat(START_COLUMNS - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StartPart(part: StartItem, modifier: Modifier) {
    val name = if (part.count > 1) "${part.item.name} \u00d7${part.count}" else part.item.name
    Column(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        ItemPicture(part.item, 62.dp, isOwned = part.isOwned)
        Body(name, 14, color = if (part.isOwned) Palette.dim else Palette.ink, weight = FontWeight.Medium, align = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun QuestionPlate(question: Plate.Question, actions: LiveTaps?, modifier: Modifier, minHeight: Dp) {
    val bought = question.bought
    Column(
        modifier = modifier.fillMaxWidth().plate().heightIn(min = if (bought == null) QUESTION_HEIGHT else minHeight).padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            if (bought != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ItemPicture(bought, 52.dp, isOwned = true)
                    Body(stringResource(Res.string.companion_bought, bought.name), 20, color = Palette.dim, weight = FontWeight.Medium)
                }
            }
            Heading(stringResource(Res.string.companion_question), 36, Modifier.padding(top = if (bought != null) 6.dp else 0.dp))
        }
        if (question.options.isEmpty()) {
            // no advice for this hero, only what the player has in mind
            WideButton(stringResource(Res.string.companion_choose), { actions?.onOther?.invoke() }, isMain = false)
            return@Column
        }
        Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
            question.options.forEach { item ->
                Option(item.name, Modifier.weight(1f), actions?.let { { it.onPick(item) } }) { ItemPicture(item, 70.dp) }
            }
            Option(stringResource(Res.string.companion_other), Modifier.weight(1f), actions?.onOther) { MoreItems() }
        }
    }
}

@Composable
private fun Option(name: String, modifier: Modifier, onClick: (() -> Unit)?, picture: @Composable () -> Unit) {
    Column(
        modifier = modifier.then(if (onClick != null) Modifier.tap(rowShape, onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        picture()
        Body(name, 15, Modifier.heightIn(min = 36.dp), weight = FontWeight.Medium, align = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun MoreItems() {
    val shape = RoundedCornerShape(7.dp)
    Box(Modifier.size(70.dp, 51.dp).border(1.dp, Palette.outline, shape), Alignment.Center) { Glyph(Res.drawable.companion_ic_more, 28.dp, color = Palette.dim) }
}

@Composable
private fun BuybackPlate(missingGold: Int, modifier: Modifier) {
    Column(modifier.fillMaxWidth().plate().padding(20.dp)) {
        if (missingGold > 0) {
            Body(stringResource(Res.string.companion_until_buyback), 22, weight = FontWeight.Medium)
            MissingGold(missingGold)
        } else {
            Heading(stringResource(Res.string.companion_has_buyback), 36)
        }
    }
}

internal val PLATE_HEIGHT = 260.dp
private val QUESTION_HEIGHT = 196.dp
private const val GOLD_SIZE = 30
private const val START_COLUMNS = 4
private const val NAME_TWO_LINES = 36
