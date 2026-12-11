package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme

/**
 * Chip of the filters above the lists (news source, stream language, match status, response category): a small tile,
 * the selected one is filled with the primary color. [count] is how many things the filter leaves.
 */
@Composable
fun FilterChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasDot: Boolean = false,
    count: Int? = null,
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(StyleKit.chipShape)
            .background(if (isSelected) AppTheme.color.primary else StyleKit.tile)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasDot) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Color.White else AppTheme.color.primary),
            )
        }
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) Color.White else AppTheme.color.textSecondaryColor,
            maxLines = 1,
        )
        if (count != null) NumberText(count.toString(), fontSize = 16.sp, color = if (isSelected) Color.White.copy(alpha = 0.8f) else StyleKit.faint)
    }
}

@Suppress("UnusedPrivateMember")
@Preview
@Composable
private fun FilterChipPreview() {
    AppTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip("All", isSelected = true, onClick = {}, count = 238)
            FilterChip("Live", isSelected = false, onClick = {}, hasDot = true)
        }
    }
}
