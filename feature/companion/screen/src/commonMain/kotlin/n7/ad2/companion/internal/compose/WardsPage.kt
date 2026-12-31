package n7.ad2.companion.internal.compose

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import kotlin.math.sqrt
import n7.ad2.companion.engine.GamePart
import n7.ad2.companion.engine.WardArea
import n7.ad2.companion.engine.WardPlace
import n7.ad2.companion.engine.wardMap
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WardsRow(onOpen: () -> Unit, modifier: Modifier = Modifier) =
    PlateRow(stringResource(Res.string.companion_wards_title), text = null, label = stringResource(Res.string.companion_wards_open), onClick = onOpen, modifier = modifier)

/** Where the professionals put their observer wards: a page to read before a match, it knows nothing about the enemies of the next one. */
@Composable
internal fun WardsPage(onBack: () -> Unit) {
    var isRadiant by rememberSaveable { mutableStateOf(true) }
    var part by rememberSaveable { mutableStateOf(GamePart.BEFORE) }
    var chosen by rememberSaveable(isRadiant, part) { mutableStateOf<Int?>(null) }
    val wards = wardMap.of(isRadiant, part)
    val switches = @Composable {
        Switches(isRadiant, part, { isRadiant = it }, { part = it })
        Answer(chosen?.let(wards::getOrNull))
    }
    val map = @Composable { under: Dp ->
        val words = stringResource(Res.string.companion_wards_title)
        MapPicture(isRadiant, Modifier.widthIn(max = mapSide(under)).fillMaxWidth(), words, areMarksRead = true) { side -> Marks(wards, isRadiant, chosen, side) { chosen = it } }
    }
    // beside the switches the map is larger there
    val isLying = windowSize.run { width > height }
    Page(header = { PageHeader(stringResource(Res.string.companion_wards_title), onBack) }, width = if (isLying) pageWidth * 2 else pageWidth) { bottom ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 18.dp)) {
            if (isLying) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Column(Modifier.weight(1f)) { switches() }
                    Box(Modifier.weight(1f), Alignment.TopCenter) { map(0.dp) }
                }
            } else {
                switches()
                map(ANSWER)
            }
            Spacer(Modifier.height(bottom + 12.dp))
        }
    }
}

@Composable
private fun Switches(isRadiant: Boolean, part: GamePart, onSide: (Boolean) -> Unit, onPart: (GamePart) -> Unit) {
    Body(pluralStringResource(Res.plurals.companion_wards_about, wardMap.matches, wardMap.patch, wardMap.matches), 16, color = Palette.dim)
    Choice(sides, isRadiant, onSide, Modifier.padding(top = 14.dp).fillMaxWidth())
    Body(stringResource(Res.string.companion_wards_minutes), 14, Modifier.padding(top = 14.dp, bottom = 8.dp), Palette.dim)
    LongChoice(parts, part, onPart, Modifier.fillMaxWidth())
}

/** Over the map, where the hand does not hide it. The hint is the longest and always keeps its place, so the map does not jump under the finger. */
@Composable
private fun Answer(ward: WardPlace?) {
    Box(Modifier.padding(vertical = 12.dp), Alignment.CenterStart) {
        Body(stringResource(Res.string.companion_wards_hint), 17, if (ward == null) Modifier else Modifier.alpha(0f).clearAndSetSemantics {})
        if (ward != null) Body(wardText(ward), 17)
    }
}

/** Marks may stand so close that a finger covers several: the nearest one is chosen, not the one that is above the others. */
@Composable
private fun Marks(wards: List<WardPlace>, isRadiant: Boolean, chosen: Int?, side: Dp, onChoose: (Int?) -> Unit) {
    val places = remember(wards) { wards.map { onPicture(it.place) } }
    Box(Modifier.fillMaxSize().pointerInput(wards) { detectTapGestures { tap -> onChoose(nearest(places, tap / size.width.toFloat(), REACH.toPx() / size.width)) } }) {
        wards.forEachIndexed { index, ward ->
            Mark(ward, "${stringResource(ward.areaFor(isRadiant).text)}. ${wardText(ward)}", places[index], index == chosen, side) { onChoose(index) }
        }
    }
}

@Composable
private fun Mark(ward: WardPlace, words: String, place: Offset, isChosen: Boolean, side: Dp, onChoose: () -> Unit) {
    val radius = LARGEST * sqrt(ward.share / MOST).coerceIn(SMALLEST, 1f)
    // the farthest places are at the very edge of the picture
    fun corner(share: Float) = (side * share - radius).coerceIn(0.dp, side - radius * 2)
    Box(
        Modifier
            .zIndex(if (isChosen) 1f else 0f)
            .offset(corner(place.x), corner(place.y))
            .size(radius * 2)
            .semantics {
                contentDescription = words
                selected = isChosen
                onClick {
                    onChoose()
                    true
                }
            }
            .drawBehind {
                val edge = (if (isChosen) 3.dp else 1.5.dp).toPx()
                drawCircle(if (isChosen) Palette.ink else Palette.base)
                drawCircle(if (isChosen) Palette.red else Palette.gold, size.width / 2 - edge)
            },
    )
}

/** @param reach farther from [tap] nothing is chosen */
internal fun nearest(places: List<Offset>, tap: Offset, reach: Float): Int? =
    places.indices.minByOrNull { (places[it] - tap).getDistance() }?.takeIf { (places[it] - tap).getDistance() <= reach }

@Composable
private fun wardText(ward: WardPlace): String {
    // up to every fourth match "one of" is closer to the truth than tenths
    val (times, of) = if (ward.share >= 28) (ward.share / 10f).roundToInt() to 10 else 1 to (100f / ward.share).roundToInt()
    val minutes = (ward.seconds / 60f).roundToInt()
    val life = when {
        ward.seconds >= WardPlace.WHOLE -> stringResource(Res.string.companion_ward_whole)
        minutes == 0 -> stringResource(Res.string.companion_ward_short)
        else -> stringResource(Res.string.companion_ward_minutes, minutes)
    }
    return "${pluralStringResource(Res.plurals.companion_ward_share, of, times, of)}, $life"
}

private val WardArea.text: StringResource
    get() = when (this) {
        WardArea.TOP_RUNE -> Res.string.companion_ward_top_rune
        WardArea.BOTTOM_RUNE -> Res.string.companion_ward_bottom_rune
        WardArea.RIVER -> Res.string.companion_ward_river
        WardArea.OWN_HALF -> Res.string.companion_ward_own
        WardArea.ENEMY_HALF -> Res.string.companion_ward_enemy
    }

private val sides = mapOf(true to Res.string.companion_habit_radiant, false to Res.string.companion_habit_dire)
private val parts = mapOf(
    GamePart.BEFORE to Res.string.companion_wards_before,
    GamePart.TO_10 to Res.string.companion_wards_to_10,
    GamePart.TO_20 to Res.string.companion_wards_to_20,
    GamePart.TO_35 to Res.string.companion_wards_to_35,
    GamePart.LATER to Res.string.companion_wards_later,
)

/** The words between the switches and the map: they are seen together. */
private val ANSWER = 80.dp

/** From the finger to a mark. */
private val REACH = 32.dp

/** The radius of the most used place, matches of a hundred that make it, and the part of the radius the rarest one has. */
private val LARGEST = 13.dp
private const val MOST = 28f
private const val SMALLEST = .45f
