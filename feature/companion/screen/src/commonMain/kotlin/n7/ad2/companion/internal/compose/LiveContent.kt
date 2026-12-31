package n7.ad2.companion.internal.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import n7.ad2.companion.engine.Buyback
import n7.ad2.companion.engine.Craft
import n7.ad2.companion.engine.Death
import n7.ad2.companion.engine.Forgotten
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.Item
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.Phase
import n7.ad2.companion.engine.RuneTimer
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What can be tapped, null on a picture of the screen and in the example. */
internal class LiveTaps(val onOpen: () -> Unit, val onPick: (Item) -> Unit, val onOther: () -> Unit, val onEnemy: (Hero) -> Unit, val onDraft: () -> Unit)

/**
 * The screen of a match with nothing but the facts: the live one, the example and the small picture on the first screen.
 *
 * @param actions null when nothing can be tapped
 * @param lesson of the last match, it is there while a hero is being picked
 * @param danger the enemy who is the strongest against the hero of the player, null when nobody is
 */
@Composable
internal fun LiveContent(
    match: LiveMatch,
    figure: Figure?,
    actions: LiveTaps?,
    lesson: Lesson? = null,
    danger: Hero? = null,
    isFaded: Boolean = false,
    isWithoutTeleport: Boolean = false,
    areKeysOn: Boolean = true,
    shift: DpOffset = DpOffset.Zero,
    insets: WindowInsets = screenInsets,
    header: @Composable () -> Unit,
) {
    val death = match.death
    val rune = match.rune
    val plate = match.plate
    val isPicking = match.phase == Phase.PICK && match.hero == null
    val direction = LocalLayoutDirection.current
    val start = insets.asPaddingValues().calculateStartPadding(direction)
    val end = insets.asPaddingValues().calculateEndPadding(direction)
    val statusBar = insets.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screen = remember(maxWidth, maxHeight, start, end, statusBar) { ScreenShape(maxWidth, maxHeight, start, end, statusBar) }
        val mood = if (death == null) Mood.EMBER else Mood.COLD
        Scene(mood, screen.placement(match), figure.takeUnless { screen.isTooLowForHero }, shift)
        if (match.phase == Phase.PICK) match.hero?.let { hero -> Box(Modifier.fillMaxSize().semantics { contentDescription = hero.name }) }
        CompositionLocalProvider(LocalFaded provides isFaded) {
            Box(Modifier.offset(shift.x, shift.y)) {
                val top = @Composable {
                    Column {
                        header()
                        Enemies(match, danger, actions?.onEnemy, Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp).widthIn(max = screen.enemiesWidth))
                    }
                }
                val facts = @Composable {
                    if (isPicking) PickHero(actions?.onDraft)
                    if (isWithoutTeleport) NoTeleport()
                    val forgotten = match.forgotten
                    if (forgotten != null) ForgottenLine(forgotten) else match.craft?.let { CraftLine(it) }
                    FreePoint(match, areKeysOn)
                    if (death != null) {
                        Respawn(death, screen)
                    } else if (rune != null) {
                        Rune(rune, if (screen.isLarge) 96 else 74)
                    }
                }
                val goal = @Composable { minHeight: Dp ->
                    if (plate != null) {
                        LivePlate(plate, match.against, actions, minHeight = minHeight)
                    } else if (isPicking && lesson != null) {
                        AdvicePlate(stringResource(Res.string.companion_last_match, lesson.heroName), lesson.advice, Modifier.fillMaxWidth())
                    }
                }
                if (screen.isWide) WideColumns(screen, insets, top, facts, goal) else OneColumn(insets, top, facts, goal)
            }
        }
    }
}

@Composable
private fun OneColumn(insets: WindowInsets, header: @Composable () -> Unit, facts: @Composable () -> Unit, plate: @Composable (minHeight: Dp) -> Unit) {
    BoxWithConstraints {
        // everything fits a phone; a split screen or a very large font scrolls
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).windowInsetsPadding(insets)) {
            Box(Modifier.padding(horizontal = 16.dp)) { header() }
            Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
            Column(Modifier.padding(start = 24.dp, end = 20.dp)) { facts() }
            Spacer(Modifier.height(28.dp))
            Box(Modifier.padding(horizontal = 16.dp)) { plate(PLATE_HEIGHT) }
        }
    }
}

@Composable
private fun WideColumns(screen: ScreenShape, insets: WindowInsets, header: @Composable () -> Unit, facts: @Composable () -> Unit, plate: @Composable (minHeight: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(insets)) {
        val plateHeight = minOf(PLATE_HEIGHT, maxHeight - 60.dp)
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight)) {
            Box(Modifier.padding(horizontal = 16.dp)) { header() }
            Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
            Column(Modifier.padding(start = 24.dp).width(this@BoxWithConstraints.maxWidth - screen.plateWidth - 60.dp)) { facts() }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp).width(screen.plateWidth)) { plate(plateHeight) }
    }
}

/** [onSettings] is null on a picture of the screen. */
@Composable
internal fun LiveHeader(match: LiveMatch, onSettings: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        val clock = match.clock
        Row(Modifier.padding(start = 8.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
            if (match.isPaused) {
                Heading(stringResource(Res.string.companion_paused), 30)
            } else if (clock != null) {
                Body(stringResource(Res.string.companion_clock), 18, color = Palette.dim)
                Number(clockText(clock), 30)
            }
        }
        SettingsButton(onSettings)
    }
}

/** The hero is not chosen yet and the screen would be empty. [onDraft] is null on a picture of the screen. */
@Composable
private fun PickHero(onDraft: (() -> Unit)?) {
    Heading(stringResource(Res.string.companion_pick_hero), 44)
    Body(stringResource(Res.string.companion_pick_hero_text), 20, Modifier.padding(top = 6.dp), Palette.dim)
    if (onDraft != null) WideButton(stringResource(Res.string.companion_draft), onDraft, Modifier.padding(top = 16.dp).widthIn(max = 340.dp), isMain = false)
}

@Composable
private fun CraftLine(craft: Craft) {
    val title = if (craft == Craft.FIRST) Res.string.companion_craft else Res.string.companion_craft_better
    Reminder(stringResource(title), stringResource(Res.string.companion_craft_text))
}

@Composable
private fun ForgottenLine(forgotten: Forgotten) {
    val text = if (forgotten.isInBackpack) Res.string.companion_in_backpack else Res.string.companion_at_base
    val name = forgotten.item.name
    Reminder(if (forgotten.isRecipe) stringResource(Res.string.companion_at_base_recipe, name) else name, stringResource(text))
}

@Composable
private fun Reminder(title: String, text: String) {
    Column(Modifier.padding(bottom = 18.dp).widthIn(max = 320.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
        Body(title, 20, color = Palette.green, weight = FontWeight.SemiBold)
        Body(text, 16, color = Palette.ink)
    }
}

@Composable
private fun NoTeleport() {
    Body(stringResource(Res.string.companion_no_teleport), 20, Modifier.padding(bottom = 14.dp), Palette.pink, FontWeight.SemiBold)
}

@Composable
private fun Rune(rune: RuneTimer, size: Int) {
    val color = if (rune.isFar) Palette.dim else Palette.blue
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(Modifier.offset((-2).dp).heightIn(min = 26.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
            Glyph(Res.drawable.companion_ic_rune, 22.dp, color = color)
            Body(stringResource(rune.title), 18, color = color, weight = FontWeight.Medium)
        }
        Number(clockText(rune.seconds), size, Modifier.padding(top = 4.dp), if (rune.isFar) Palette.dim else Palette.ink)
    }
}

private val RuneTimer.title: StringResource
    get() = when {
        isFar -> Res.string.companion_rune_far
        kind == RuneTimer.Kind.WATER -> Res.string.companion_rune_water
        else -> Res.string.companion_rune_power
    }

@Composable
private fun Respawn(death: Death, screen: ScreenShape) {
    val size = if (screen.isLow) 124 else 152
    Column(Modifier.fillMaxWidth().shade().semantics(mergeDescendants = true) {}) {
        Body(stringResource(Res.string.companion_respawn), 20, color = Palette.cold, weight = FontWeight.Medium)
        Number(clockText(death.seconds), size, Modifier.offset((-7).dp), lineHeight = size - 8, letterSpacing = (-.025).em)
    }
    death.buyback?.let { BuybackLine(it) }
}

@Composable
private fun BuybackLine(buyback: Buyback) {
    Row(Modifier.padding(top = 12.dp).heightIn(min = 56.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        val stays = buyback == Buyback.STAYS
        Box(Modifier.width(52.dp), Alignment.Center) {
            Glyph(if (stays) Res.drawable.companion_ic_check else Res.drawable.companion_ic_cross, 28.dp, color = if (stays) Palette.green else Palette.dim)
        }
        Body(stringResource(if (stays) Res.string.companion_buyback_stays else Res.string.companion_buyback_spent), 24, weight = FontWeight.SemiBold)
    }
}

/** The clock of the phone in the design, 47 dp high, and the air under it. */
private val DESIGN_TOP = 55.dp

/** A soft dark spot behind a number that stands on the hero. */
private fun Modifier.shade(): Modifier = drawWithCache {
    val center = Offset(0f, size.height * .55f)
    val radius = 320.dp.toPx()
    val dark = Brush.radialGradient(listOf(Color(0x9E141213), Color(0x00141213)), center, radius)
    onDrawBehind { scale(1f, size.height * .65f / radius, pivot = center) { drawCircle(dark, radius, center) } }
}

/**
 * The window of a match. The design is drawn for 390x844, 844x390 and 690x717, the rest is between them.
 *
 * @param start taken by the camera or the bars at this side, and at the other one - [end]
 * @param top taken by the clock and the camera, the header starts under it
 */
private class ScreenShape(private val width: Dp, private val height: Dp, private val start: Dp, private val end: Dp, private val top: Dp) {
    val isWide = width >= 600.dp
    val isLow = height < 740.dp
    val isLarge = isWide && height >= 600.dp

    /** In a low narrow window the plate and the timer take everything, lying on its side the phone has room beside them. */
    val isTooLowForHero = !isWide && height < 600.dp
    val plateWidth: Dp = if (isLarge) minOf(width * .525f, 440.dp) else minOf(width * .525f, 384.dp)

    /** On its side the phone has the plate beside the faces, they stop before it. */
    val enemiesWidth: Dp = if (isWide && !isLarge) width - start - end - plateWidth - 48.dp else Dp.Infinity

    fun placement(match: LiveMatch): Placement = when {
        isLarge -> large(match.death)
        isWide -> lying(match.death)
        else -> standing(match)
    }

    private fun standing(match: LiveMatch): Placement {
        val scale = minOf(width / 390.dp, height / 844.dp)
        // the header goes down with the clock and would cover the helmet
        val lower = maxOf(top - DESIGN_TOP, 0.dp)
        fun place(faceX: Int, faceY: Int, size: Int, fade: ClosedRange<Dp>, left: Int, soft: Int) = Placement(
            face = DpOffset(width - 390.dp * scale + faceX.dp * scale, faceY.dp * scale + lower),
            width = size.dp * scale,
            fade = fade.start * scale..fade.endInclusive * scale,
            left = width - (390 - left).dp * scale..width - (390 - left - soft).dp * scale,
            glow = 420.dp * maxOf(scale, 1f),
            sparks = if (isLow) 110.dp else fade.endInclusive * scale * .68f,
        )
        val death = match.death
        return when {
            death != null && death.buyback != null -> place(292, 222, 640, 230.dp..420.dp, 168, 38)
            death != null -> place(282, 240, 700, 290.dp..500.dp, 168, 38)
            match.phase == Phase.PLAY -> place(268, 222, 640, 330.dp..540.dp, 168, 38)
            else -> place(236, 270, 800, 420.dp..610.dp, 0, 90)
        }
    }

    private fun lying(death: Death?): Placement {
        val scale = height / 390.dp
        val plateStart = width - end - 16.dp - plateWidth
        // a short phone has no room for the title, the hero and the plate: a part of the hero goes under the plate
        val faceX = maxOf(plateStart - (if (death == null) 128 else 98).dp * scale, start + 200.dp)
        return Placement(
            face = DpOffset(faceX, 118.dp * scale),
            width = 520.dp * scale,
            fade = if (death == null) 240.dp * scale..380.dp * scale else 170.dp * scale..270.dp * scale,
            left = faceX - 84.dp * scale..faceX - 54.dp * scale,
            right = plateStart - 54.dp..plateStart - 4.dp,
        )
    }

    private fun large(death: Death?): Placement {
        val scale = minOf(width / 690.dp, height / 717.dp)
        val faceX = width * .58f
        return Placement(
            face = DpOffset(faceX, 236.dp * scale),
            width = 860.dp * scale,
            fade = if (death == null) 300.dp * scale..560.dp * scale else 260.dp * scale..470.dp * scale,
            left = faceX - 132.dp * scale..faceX - 98.dp * scale,
            glow = 640.dp * scale,
        )
    }
}
