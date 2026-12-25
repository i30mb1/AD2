package n7.ad2.sections.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.sections.resources.Res
import n7.ad2.sections.resources.section_companion
import n7.ad2.sections.resources.section_games
import n7.ad2.sections.resources.section_heroes
import n7.ad2.sections.resources.section_items
import n7.ad2.sections.resources.section_match
import n7.ad2.sections.resources.section_news
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val barColor = Color(0xFF17181A)
private val lineColor = Color(0x14FFFFFF)
private val dimColor = Color(0xFF8E9297)

/**
 * The beginning of a section with the bar of all of them: under it on a phone, on the side where there is little height.
 *
 * The section has one place in both, so a turn of the phone does not build it anew. The bar lies over what sticks out of the section.
 */
@Composable
internal fun SectionFrame(selected: Section, onPick: (Section) -> Unit, content: @Composable () -> Unit) {
    val window = LocalWindowInfo.current.containerSize
    val isBarBeside = window.width > window.height
    val edge = WindowInsets.safeDrawing.only(if (isBarBeside) WindowInsetsSides.Start else WindowInsetsSides.Bottom)
    Layout(
        content = {
            Box(Modifier.consumeWindowInsets(edge)) { content() }
            if (isBarBeside) SideBar(selected, onPick) else BottomBar(selected, onPick)
        },
        modifier = Modifier.fillMaxSize(),
    ) { (section, bar), constraints ->
        val placedBar = bar.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val left = if (isBarBeside) placedBar.width else 0
        val under = if (isBarBeside) 0 else placedBar.height
        val placedSection = section.measure(Constraints.fixed(constraints.maxWidth - left, constraints.maxHeight - under))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placedSection.placeRelative(left, 0)
            placedBar.placeRelative(0, constraints.maxHeight - placedBar.height)
        }
    }
}

@Composable
private fun SideBar(selected: Section, onPick: (Section) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(barColor)
            .drawBehind { drawLine(lineColor, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .width(80.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.Center,
    ) { SectionButtons(selected, onPick, Modifier.fillMaxWidth().weight(1f, fill = false).height(64.dp)) }
}

@Composable
private fun BottomBar(selected: Section, onPick: (Section) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(barColor)
            .drawBehind { drawLine(lineColor, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.widthIn(max = 560.dp).selectableGroup()) { SectionButtons(selected, onPick, Modifier.weight(1f).height(54.dp)) }
    }
}

@Composable
private fun SectionButtons(selected: Section, onPick: (Section) -> Unit, modifier: Modifier) {
    Section.entries.forEach { section -> SectionButton(section, section == selected, onClick = { onPick(section) }, modifier) }
}

@Composable
private fun SectionButton(section: Section, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val color = if (isSelected) AppTheme.color.primary else dimColor
    Column(
        modifier = modifier.selectable(isSelected, remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(section.icon), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Text(
            text = stringResource(section.title),
            color = color,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

private val Section.icon: DrawableResource
    get() = when (this) {
        Section.HEROES -> Res.drawable.section_heroes
        Section.ITEMS -> Res.drawable.section_items
        Section.MATCH -> Res.drawable.section_companion
        Section.NEWS -> Res.drawable.section_news
        Section.GAMES -> Res.drawable.section_games
    }

private val Section.title: StringResource
    get() = when (this) {
        Section.HEROES -> Res.string.section_heroes
        Section.ITEMS -> Res.string.section_items
        Section.MATCH -> Res.string.section_match
        Section.NEWS -> Res.string.section_news
        Section.GAMES -> Res.string.section_games
    }
