package n7.ad2.games.internal.games.guess.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.games.internal.compose.CircleLetter
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.GamePicture
import n7.ad2.games.internal.compose.GoldColor
import n7.ad2.games.internal.compose.paint
import n7.ad2.games.internal.games.guess.GuessColumn
import n7.ad2.games.internal.games.guess.GuessHero
import n7.ad2.games.internal.games.guess.GuessMark
import n7.ad2.games.internal.games.guess.GuessTry
import n7.ad2.games.internal.games.guess.GuessViewModel
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.resources.*
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.Role
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The latest try first, it is told as soon as it is there */
@Composable
internal fun TryRows(state: GuessViewModel.State) {
    val latest = state.tries.lastOrNull()
    state.tries.asReversed().forEach { row ->
        key(row.hero.name) { TryRow(row, isTwin = row.hero != state.hidden && row.marks.all { it == GuessMark.RIGHT }, isLatest = row == latest) }
    }
}

/**
 * A named hero with his roles and a cell for every column. [isTwin] - all the cells are right, but another hero is hidden.
 * With large letters on a narrow phone the picture gives its place to the words and the cells go first: the keyboard leaves room for little else.
 */
@Composable
private fun TryRow(row: GuessTry, isTwin: Boolean, isLatest: Boolean) {
    val hero = row.hero
    val roles = hero.roles.map { stringResource(it.words) }.joinToString(", ")
    val twin = if (isTwin) stringResource(Res.string.guess_twin) else null
    val spoken = GuessColumn.entries.zip(row.marks).map { (column, mark) ->
        val value = if (column == GuessColumn.ROLES) roles else hero.value(column, mark)
        "${stringResource(column.words)}: $value, ${stringResource(mark.words)}"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = (listOf(hero.name) + spoken + listOfNotNull(twin)).joinToString(". ")
                if (isLatest) liveRegion = LiveRegionMode.Polite
            }
            .clip(RoundedCornerShape(12.dp))
            .background(AppTheme.color.surface)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BoxWithConstraints {
            val isCramped = maxWidth / LocalDensity.current.fontScale < FiveInLine
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isCramped) {
                    HeroName(hero)
                    Cells(row, inLine = 3)
                    Roles(roles)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GamePicture(hero.imageUrl, contentDescription = null, modifier = Modifier.size(60.dp, 34.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
                        Column {
                            HeroName(hero)
                            Roles(roles)
                        }
                    }
                    Cells(row, inLine = GuessColumn.entries.size)
                }
            }
        }
        if (twin != null) Text(twin, color = GoldColor, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HeroName(hero: GuessHero) = Text(hero.name, color = AppTheme.color.textColor, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Roles(roles: String) = Text(roles, color = DimColor, fontSize = 11.sp, lineHeight = 14.sp)

/** Five cells in a line, or three and two when their words would be torn */
@Composable
private fun Cells(row: GuessTry, inLine: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        GuessColumn.entries.zip(row.marks).chunked(inLine).forEach { cells ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.forEach { (column, mark) -> Cell(mark, row.hero.value(column, mark), stringResource(column.words), Modifier.weight(1f)) }
                repeat(inLine - cells.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Cell(mark: GuessMark, value: String, column: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(8.dp)).background(mark.paint).padding(horizontal = 3.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CellWord(mark.sign, mark.ink, 15.sp, FontWeight.ExtraBold)
        CellWord(value, mark.ink, 12.sp, FontWeight.Bold)
        CellWord(column, mark.ink, 10.sp, FontWeight.Normal)
    }
}

/** A line of one height whatever its letters are: a word that is wider than the cell is set smaller */
@Composable
private fun CellWord(text: String, color: Color, fontSize: TextUnit, fontWeight: FontWeight) {
    val height = with(LocalDensity.current) { (fontSize * 1.3f).toDp() }
    Box(Modifier.height(height), contentAlignment = Alignment.Center) {
        BasicText(text, style = TextStyle(color = color, fontWeight = fontWeight), maxLines = 1, autoSize = FittingLetters(smallest = fontSize * 0.6f, largest = fontSize))
    }
}

/** A mark alone, for what the marks mean */
@Composable
internal fun MarkCell(mark: GuessMark) {
    Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(mark.paint).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        CircleLetter(mark.sign, mark.ink, 15.sp, circle = 28.dp, FontWeight.ExtraBold)
    }
}

private val FiveInLine = 200.dp

private val GuessMark.sign: String
    get() = when (this) {
        GuessMark.RIGHT -> "✓"
        GuessMark.PARTLY -> "≈"
        GuessMark.WRONG -> "✕"
        GuessMark.HIGHER -> "↑"
        GuessMark.LOWER -> "↓"
    }

private val GuessMark.ink: Color get() = if (this == GuessMark.PARTLY) Ink else Color.White

internal val GuessMark.words: StringResource
    get() = when (this) {
        GuessMark.RIGHT -> Res.string.guess_mark_right
        GuessMark.PARTLY -> Res.string.guess_mark_partly
        GuessMark.WRONG -> Res.string.guess_mark_wrong
        GuessMark.HIGHER -> Res.string.guess_mark_higher
        GuessMark.LOWER -> Res.string.guess_mark_lower
    }

private val GuessColumn.words: StringResource
    get() = when (this) {
        GuessColumn.ATTRIBUTE -> Res.string.guess_column_attribute
        GuessColumn.ATTACK -> Res.string.guess_column_attack
        GuessColumn.COMPLEXITY -> Res.string.guess_column_complexity
        GuessColumn.ROLES -> Res.string.guess_column_roles
        GuessColumn.RANGE -> Res.string.guess_column_range
    }

/** What stands in a cell: of the named hero, and for the roles how many of them fit, they are listed under the name */
@Composable
private fun GuessHero.value(column: GuessColumn, mark: GuessMark): String = when (column) {
    GuessColumn.ATTRIBUTE -> stringResource(attribute.words)
    GuessColumn.ATTACK -> stringResource(if (attackType == AttackType.MELEE) Res.string.mid_melee else Res.string.mid_ranged)
    GuessColumn.COMPLEXITY -> "$complexity"
    GuessColumn.ROLES -> stringResource(
        when (mark) {
            GuessMark.RIGHT -> Res.string.guess_roles_right
            GuessMark.PARTLY -> Res.string.guess_roles_partly
            else -> Res.string.guess_roles_wrong
        },
    )
    GuessColumn.RANGE -> "$attackRange"
}

private val HeroAttribute.words: StringResource
    get() = when (this) {
        HeroAttribute.STRENGTH -> Res.string.guess_strength
        HeroAttribute.AGILITY -> Res.string.guess_agility
        HeroAttribute.INTELLIGENCE -> Res.string.guess_intelligence
        HeroAttribute.UNIVERSAL -> Res.string.guess_universal
    }

private val Role.words: StringResource
    get() = when (this) {
        Role.CARRY -> Res.string.guess_role_carry
        Role.SUPPORT -> Res.string.guess_role_support
        Role.NUKER -> Res.string.guess_role_nuker
        Role.DISABLER -> Res.string.guess_role_disabler
        Role.JUNGLER -> Res.string.guess_role_jungler
        Role.DURABLE -> Res.string.guess_role_durable
        Role.ESCAPE -> Res.string.guess_role_escape
        Role.PUSHER -> Res.string.guess_role_pusher
        Role.INITIATOR -> Res.string.guess_role_initiator
    }
