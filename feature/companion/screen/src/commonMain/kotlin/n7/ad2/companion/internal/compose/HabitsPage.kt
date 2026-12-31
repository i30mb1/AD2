package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.Habits
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What is repeated most often in the last matches; a tap tells about all the deaths. */
@Composable
internal fun HabitRow(habits: Habits, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val (cause, times) = habits.causes.first()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tap(plateShape, stringResource(Res.string.companion_habit_open), onOpen)
            .plate()
            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Body(stringResource(cause.habit), 18, weight = FontWeight.Medium)
            Body(pluralStringResource(Res.plurals.companion_habit_times, habits.deaths, times, habits.deaths), 16, color = Palette.dim)
        }
        Glyph(Res.drawable.companion_ic_next, 22.dp, color = Palette.dim)
    }
}

/** Why and where the hero died in the last matches. */
@Composable
internal fun HabitsPage(habits: Habits, onBack: () -> Unit) {
    val isWide = windowSize.width >= WIDE
    Page(header = { PageHeader(stringResource(Res.string.companion_habit_title), onBack) }, width = if (isWide) pageWidth * 2 else pageWidth) { bottom ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                    Column(Modifier.weight(1f)) { Causes(habits) }
                    Column(Modifier.weight(1f)) { Places(habits) }
                }
            } else {
                Causes(habits)
                Places(habits)
            }
            Spacer(Modifier.height(bottom + 12.dp))
        }
    }
}

@Composable
private fun Causes(habits: Habits) {
    Body(stringResource(Res.string.companion_habit_matches, habits.matches), 16, Modifier.padding(top = 18.dp), Palette.dim)
    Title(Res.string.companion_habit_causes)
    habits.causes.forEach { (cause, times) ->
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(bottom = 18.dp)) {
            Body(stringResource(cause.text), 17, weight = FontWeight.Medium)
            Body(pluralStringResource(Res.plurals.companion_habit_times, habits.deaths, times, habits.deaths), 16, Modifier.padding(bottom = 6.dp), Palette.dim)
            Segment(times.toFloat() / habits.deaths, SegmentLook.QUIET)
        }
    }
    Body(stringResource(Res.string.companion_habit_causes_text), 15, color = Palette.dim)
}

/** The bases of the two sides are in different corners, so each side has its own map. */
@Composable
private fun Places(habits: Habits) {
    val sides = listOf(true to habits.onRadiant, false to habits.onDire).filter { (_, places) -> places.isNotEmpty() }.toMap()
    if (sides.isEmpty()) return
    var chosen by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val isRadiant = chosen?.takeIf(sides::containsKey) ?: sides.maxBy { it.value.size }.key
    val side = mapSide(under = CHOICE)
    Title(Res.string.companion_habit_map)
    if (sides.size > 1) {
        val names = mapOf(true to Res.string.companion_habit_radiant, false to Res.string.companion_habit_dire)
        Choice(names, isRadiant, { chosen = it }, Modifier.widthIn(max = side.coerceAtLeast(CHOICE_WIDTH)).fillMaxWidth().padding(bottom = 10.dp))
    }
    MapPicture(isRadiant, Modifier.widthIn(max = side).fillMaxWidth()) { Dots(sides.getValue(isRadiant)) }
}

/** Fifty gravestones would cover the map; where the dots lie on each other the place is brighter. */
@Composable
private fun Dots(places: List<MapShare>) = Canvas(Modifier.fillMaxSize()) {
    places.forEach { place ->
        val center = onPicture(place) * size.width
        drawCircle(Palette.base.copy(alpha = .6f), 6.5.dp.toPx(), center)
        drawCircle(Palette.red.copy(alpha = .85f), 5.dp.toPx(), center)
    }
}

private val DeathCause.habit: StringResource
    get() = when (this) {
        DeathCause.BAR_UNUSED -> Res.string.companion_habit_bar
        DeathCause.ENEMIES_MISSING -> Res.string.companion_habit_missing
        DeathCause.ALONE -> Res.string.companion_habit_alone
        DeathCause.LOW_HEALTH -> Res.string.companion_habit_health
        DeathCause.GOLD_UNSPENT -> Res.string.companion_habit_gold
        DeathCause.NO_BUYBACK -> Res.string.companion_habit_buyback
    }

private val DeathCause.text: StringResource
    get() = when (this) {
        DeathCause.BAR_UNUSED -> Res.string.companion_death_bar
        DeathCause.ENEMIES_MISSING -> Res.string.companion_death_missing
        DeathCause.ALONE -> Res.string.companion_death_alone
        DeathCause.LOW_HEALTH -> Res.string.companion_death_health
        DeathCause.GOLD_UNSPENT -> Res.string.companion_habit_death_gold
        DeathCause.NO_BUYBACK -> Res.string.companion_death_buyback
    }

/** The switch of the sides with the air under it. */
private val CHOICE = 58.dp
private val CHOICE_WIDTH = 240.dp
