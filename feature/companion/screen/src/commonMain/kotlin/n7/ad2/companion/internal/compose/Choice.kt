package n7.ad2.companion.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Two or three words side by side, one of them is chosen. */
@Composable
internal fun <T> Choice(options: Map<T, StringResource>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    // the largest letters would tear the words
    LimitedFont(LETTERS) {
        Row(modifier.background(Palette.track, CircleShape).selectableGroup()) {
            options.forEach { (option, name) ->
                Option(name, option == selected, { onSelect(option) }, Modifier.weight(1f))
            }
        }
    }
}

/** More words than may fit side by side: then they stand in two lines, and none is left alone in the second one. */
@Composable
internal fun <T> LongChoice(options: Map<T, StringResource>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val wanted = options.values.map { maxOf(bodyWidth(stringResource(it), 16) + SIDES * 2, LEAST) }.reduce(Dp::plus)
    BoxWithConstraints(modifier) {
        val inLine = if (wanted <= maxWidth) options.size else (options.size + 1) / 2
        FlowRow(Modifier.fillMaxWidth().background(Palette.track, RoundedCornerShape(LEAST / 2)).selectableGroup(), Arrangement.SpaceBetween, maxItemsInEachRow = inLine) {
            options.forEach { (option, name) -> Option(name, option == selected, { onSelect(option) }, Modifier.widthIn(min = LEAST)) }
        }
    }
}

@Composable
private fun Option(name: StringResource, isSelected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressFeedback(CircleShape, interactions)
            .selectable(isSelected, interactions, indication = null, role = Role.RadioButton, onClick = onSelect)
            .then(if (isSelected) Modifier.background(Palette.track, CircleShape).border(1.dp, Palette.outline, CircleShape) else Modifier)
            .heightIn(min = LEAST)
            .padding(horizontal = SIDES),
        contentAlignment = Alignment.Center,
    ) {
        Body(stringResource(name), 16, color = if (isSelected) Palette.ink else Palette.dim, weight = FontWeight.Medium, maxLines = 1)
    }
}

private const val LETTERS = 1.3f

/** The least side of an option, and the room beside its word. */
private val LEAST = 48.dp
private val SIDES = 8.dp
