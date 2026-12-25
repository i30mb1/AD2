package n7.ad2.games.internal.games.show.compose

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.LineColor
import n7.ad2.games.internal.compose.PlayerColors
import n7.ad2.games.internal.compose.ShowGold
import n7.ad2.games.internal.compose.StandingRow
import n7.ad2.games.internal.compose.XpLine
import n7.ad2.games.internal.compose.points
import n7.ad2.games.internal.compose.pressClickable
import n7.ad2.games.internal.dayTitle
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The result of the day: how many right, the points, a cell per question, the streak and who nearby played it today */
@Composable
internal fun ColumnScope.DailyEnd(state: ShowViewModel.State, actions: ShowActions, online: Boolean) {
    val match = state.match
    val answers = match.rounds.map { match.answerOf(state.meId, it.index) }
    val correct = answers.count { it?.correct == true }
    val total = answers.sumOf { it?.points ?: 0 }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text(stringResource(Res.string.daily), color = AppTheme.color.textColor, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(dayTitle(state.date), color = DimColor, fontSize = 14.sp)
        }
        PaperPanel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                BigNumber("$correct", stringResource(Res.string.daily_of, match.rounds.size))
                BigNumber(points(total), pluralStringResource(Res.plurals.daily_points, total.absoluteValue))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            match.rounds.chunked(5).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { round -> RoundCell(round, answers[round.index], Modifier.weight(1f)) }
                }
            }
        }
        if (state.streak > 0) Text(pluralStringResource(Res.plurals.daily_streak, state.streak, state.streak), color = AppTheme.color.textColor, fontSize = 14.sp)
        XpLine(state.xp)
        if (online) Nearby(state)
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val shape = RoundedCornerShape(12.dp)
        Text(
            text = stringResource(Res.string.daily_share),
            color = Ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).pressClickable(onClick = actions.onShare).clip(shape).background(ShowGold).padding(15.dp),
        )
        Text(
            text = stringResource(Res.string.daily_to_games),
            color = AppTheme.color.textColor,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).pressClickable(onClick = actions.onOtherGame).clip(shape).border(1.dp, LineColor, shape).padding(15.dp),
        )
    }
}

@Composable
private fun BigNumber(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Ink, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = InkDim, fontSize = 13.sp)
    }
}

@Composable
private fun Nearby(state: ShowViewModel.State) {
    Text(stringResource(Res.string.daily_nearby), color = DimColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    if (state.nearby.none { it.playerId != state.meId }) {
        Text(stringResource(Res.string.daily_nearby_empty), color = AppTheme.color.textSecondaryColor, fontSize = 13.sp, lineHeight = 18.sp)
    } else {
        // the result of mine and of the others comes in as they are saved: the table grows smoothly
        Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.nearby.forEachIndexed { place, record ->
                StandingRow(place + 1, record.playerName, record.score, isMe = record.playerId == state.meId, PlayerColors[place % PlayerColors.size])
            }
        }
    }
}
