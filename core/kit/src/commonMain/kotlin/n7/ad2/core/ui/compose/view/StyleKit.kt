package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.Icon
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.kit.resources.*
import n7.ad2.core.ui.compose.AppTheme
import org.jetbrains.compose.resources.Font

/**
 * The look the screens share, taken from the main menu: numbers in the font of the AD2 logo, rounded tiles instead of
 * pills and circles, the picked thing filled with the accent color, a red mark before a section title.
 */
object StyleKit {
    /** Font of the logo, digits and latin only: for numbers, never for text. */
    val numberFont: FontFamily
        @Composable get() {
            val font = Font(Res.font.iceland_normal)
            return remember(font) { FontFamily(font) }
        }

    /** Background of a tile that lies on the screen background. */
    val tile = Color(0xFF2B2D32)
    val gold = Color(0xFFF2C14E)
    val good = Color(0xFF6FE0A6)
    val bad = Color(0xFFFF8A7E)
    val faint = Color(0xFF8E9297)
    val hairline = Color(0x14FFFFFF)

    val chipShape = RoundedCornerShape(10.dp)
    val tileShape = RoundedCornerShape(12.dp)
    val cardShape = RoundedCornerShape(14.dp)
}

/** A number in the logo font. The font is small for its size, so it is set about a third larger than the text around it. */
@Composable
fun NumberText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.color.textColor,
) {
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(fontFamily = StyleKit.numberFont, fontSize = fontSize, lineHeight = fontSize),
        color = color,
        maxLines = 1,
    )
}

/** Title of a part of a screen: a red mark, capitals, and what is on the right of it (a count, a source). A note that does not fit beside the title goes under it. */
@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    val mark = AppTheme.color.primary
    Layout(
        content = {
            Text(
                text = title.uppercase(),
                style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp),
                color = AppTheme.color.textColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .drawBehind {
                        val height = 13.dp.toPx()
                        drawRoundRect(mark, topLeft = Offset(0f, (size.height - height) / 2), size = Size(4.dp.toPx(), height), cornerRadius = CornerRadius(1.dp.toPx()))
                    }
                    .padding(start = 12.dp)
                    .semantics { heading() },
            )
            if (trailing != null) Text(text = trailing, fontSize = 12.sp, lineHeight = 18.sp, color = StyleKit.faint, modifier = Modifier.padding(start = 12.dp))
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val width = constraints.maxWidth
        val title = measurables[0]
        val note = measurables.getOrNull(1)?.measure(loose)
        val room = width - (note?.width ?: 0)
        // for a count the title takes one more line, its words are not broken
        val isCount = note != null && note.width <= width / 4
        val needed = if (isCount) title.minIntrinsicWidth(Constraints.Infinity) else title.maxIntrinsicWidth(Constraints.Infinity)
        val isBeside = note == null || needed <= room
        val name = title.measure(if (isBeside) loose.copy(maxWidth = room) else loose)
        if (note == null || isBeside) {
            val height = maxOf(name.height, note?.height ?: 0)
            layout(width, height) {
                name.placeRelative(0, (height - name.height) / 2)
                note?.placeRelative(width - note.width, (height - note.height) / 2)
            }
        } else {
            layout(width, name.height + note.height) {
                name.placeRelative(0, 0)
                note.placeRelative(0, name.height)
            }
        }
    }
}

/** The name of a section of the app, the largest text of its screen. */
@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        fontSize = 30.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.3).sp,
        color = AppTheme.color.textColor,
        maxLines = 1,
        modifier = modifier.semantics { heading() },
    )
}

/** Square button with an icon, the size of a finger: back, search, play. [isFilled] is the pressed-in state, e.g. a playing line. */
@Composable
fun TileButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isFilled: Boolean = false,
    background: Color = StyleKit.tile,
    tint: Color = AppTheme.color.textColor,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(StyleKit.tileShape)
            .background(if (isFilled) AppTheme.color.primary else background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = if (isFilled) Color.White else tint, modifier = Modifier.size(size / 2))
    }
}

/** A few options of which one is open, side by side in one tile: tabs of a page, a level, a language. */
@Composable
fun SegmentedTabs(
    titles: List<String>,
    selected: Int,
    onSelect: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
    height: Dp = 36.dp,
    segmentWidth: Dp? = null,
    background: Color = StyleKit.tile,
) {
    Row(
        modifier = modifier
            .clip(StyleKit.tileShape)
            .background(background)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        titles.forEachIndexed { index, title ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .then(if (segmentWidth != null) Modifier.width(segmentWidth) else Modifier.weight(1f))
                    .height(height)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) AppTheme.color.primary else Color.Transparent)
                    .selectable(selected = isSelected, role = role) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                // a large system font on a narrow phone: a smaller word is better than a half of it
                BasicText(
                    text = title,
                    style = LocalTextStyle.current.copy(
                        color = if (isSelected) Color.White else AppTheme.color.textSecondaryColor,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        // a fixed one is too high for the segment at any font size
                        lineHeight = TextUnit.Unspecified,
                    ),
                    maxLines = 1,
                    autoSize = FittingLetters(smallest = 8.sp, largest = 14.sp),
                )
            }
        }
    }
}
