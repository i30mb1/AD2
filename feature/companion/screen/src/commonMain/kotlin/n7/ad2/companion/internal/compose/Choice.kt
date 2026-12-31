package n7.ad2.companion.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
                val isSelected = option == selected
                val interactions = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .pressFeedback(CircleShape, interactions)
                        .selectable(isSelected, interactions, indication = null, role = Role.RadioButton) { onSelect(option) }
                        .then(if (isSelected) Modifier.background(Palette.track, CircleShape).border(1.dp, Palette.outline, CircleShape) else Modifier)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Body(stringResource(name), 16, color = if (isSelected) Palette.ink else Palette.dim, weight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

private const val LETTERS = 1.3f
