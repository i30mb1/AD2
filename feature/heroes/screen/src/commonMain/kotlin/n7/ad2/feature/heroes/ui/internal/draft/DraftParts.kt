package n7.ad2.feature.heroes.ui.internal.draft

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.Icon
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.WholeWords
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.Counterpick
import n7.ad2.heroes.resources.*
import org.jetbrains.compose.resources.stringResource

/** The faces are one group on a wide screen too. */
private val WIDEST_TEAM = 560.dp
private val PLACE_HEIGHT = 60.dp

/** Five places: a tap on an empty one asks for a hero, a tap on a hero takes him back. */
@Composable
internal fun Enemies(enemies: List<VOHero.Body>, onAdd: () -> Unit, onRemove: (VOHero.Body) -> Unit, onReset: () -> Unit) {
    Column(Modifier.widthIn(max = WIDEST_TEAM)) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(Res.string.draft_enemies), Modifier.weight(1f))
            if (enemies.isNotEmpty()) Reset(onReset)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(TEAM) { place ->
                val enemy = enemies.getOrNull(place)
                val modifier = Modifier.weight(1f).height(PLACE_HEIGHT).clip(StyleKit.chipShape).background(StyleKit.tile)
                if (enemy == null) EmptyPlace(onAdd, modifier) else EnemyPlace(enemy, onRemove, modifier)
            }
        }
    }
}

@Composable
private fun Reset(onReset: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(StyleKit.chipShape).clickable(role = Role.Button, onClick = onReset).padding(horizontal = 12.dp), Alignment.Center) {
        Text(stringResource(Res.string.draft_reset), fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.primary)
    }
}

@Composable
private fun EmptyPlace(onAdd: () -> Unit, modifier: Modifier) {
    Box(modifier.border(1.dp, StyleKit.hairline, StyleKit.chipShape).clickable(role = Role.Button, onClick = onAdd), Alignment.Center) {
        Icon(Icons.Default.Add, stringResource(Res.string.draft_add), Modifier.size(24.dp), AppTheme.color.primary)
    }
}

@Composable
private fun EnemyPlace(enemy: VOHero.Body, onRemove: (VOHero.Body) -> Unit, modifier: Modifier) {
    Box(modifier.clickable(onClickLabel = stringResource(Res.string.draft_remove), role = Role.Button) { onRemove(enemy) }) {
        Picture(enemy.imageUrl, enemy.name, Modifier.fillMaxSize(), ContentScale.Crop)
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp).background(Color.Black.copy(alpha = .65f), CircleShape).padding(3.dp),
        )
    }
}

/** The hero and why he is good, in words: the numbers behind them are not the chance to win. */
@Composable
internal fun Pick(pick: Counterpick, onHero: (name: String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StyleKit.tileShape)
            .background(StyleKit.tile)
            .clickable(role = Role.Button) { onHero(pick.heroName) }
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Picture(pick.avatarUrl, null, Modifier.size(80.dp, 45.dp).clip(AppTheme.shape.small), ContentScale.Crop)
        Column(Modifier.weight(1f)) {
            BasicText(
                text = pick.heroName,
                style = LocalTextStyle.current.copy(lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor),
                autoSize = WholeWords(16.sp),
            )
            Reason(stringResource(Res.string.draft_strong, together(pick.strong)), StyleKit.good)
            if (pick.weak.isNotEmpty()) Reason(stringResource(Res.string.draft_weak, together(pick.weak)), StyleKit.bad)
        }
    }
}

@Composable
private fun Reason(text: String, color: Color) = Text(text, Modifier.padding(top = 2.dp), fontSize = 13.sp, lineHeight = 17.sp, color = color)

/** "Axe, Lina and Lion". */
@Composable
private fun together(names: List<String>): String =
    if (names.size < 2) names.single() else stringResource(Res.string.draft_and, names.dropLast(1).joinToString(), names.last())
