package n7.ad2.games.internal.games.invoker.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.EndActions
import n7.ad2.games.internal.compose.EndRecord
import n7.ad2.games.internal.compose.PlayerColors
import n7.ad2.games.internal.compose.ShowGold
import n7.ad2.games.internal.compose.StandingRow
import n7.ad2.games.internal.compose.XpLine
import n7.ad2.games.internal.compose.points
import n7.ad2.games.internal.games.invoker.InvokerViewModel
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.stringResource

/** The minute is over: the score, how many spells, the best streak and the misses; over the network all the players */
@Composable
internal fun ColumnScope.InvokerEnd(state: InvokerViewModel.State, actions: InvokerActions) {
    val run = state.run
    val best = state.leader?.score
    val title = when {
        state.mode != GameMode.VERSUS || best == null -> Res.string.invoker_end_time
        run.score > best -> Res.string.end_win
        run.score < best -> Res.string.end_lose
        else -> Res.string.end_draw
    }
    val total = if (state.mode == GameMode.COOP) state.teamScore else run.score
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(title), color = AppTheme.color.textColor, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(Res.string.show_points, points(total)), color = ShowGold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        XpLine(state.xp)
        if (state.rivals.isNotEmpty()) {
            val you = stringResource(Res.string.show_you)
            // me first in the colors as in the show, then the others in the order of the room
            val rows = (listOf(Triple(you, run.score, 0)) + state.rivals.mapIndexed { index, rival -> Triple(rival.name, rival.score, index + 1) }).sortedByDescending { it.second }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEachIndexed { place, (name, score, color) ->
                    StandingRow(place + 1, name, score, isMe = color == 0, PlayerColors[color % PlayerColors.size])
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EndStat(run.invoked.toString(), stringResource(Res.string.invoker_stat_invoked), Modifier.weight(1f))
            EndStat(run.bestStreak.toString(), stringResource(Res.string.invoker_stat_streak), Modifier.weight(1f))
            EndStat(run.mistakes.toString(), stringResource(Res.string.invoker_stat_mistakes), Modifier.weight(1f))
        }
        if (state.rivals.any { it.left }) Text(stringResource(Res.string.end_peer_left), color = DimColor, fontSize = 13.sp)
        EndRecord(state.record, state.mode)
    }
    Spacer(Modifier.height(12.dp))
    EndActions(state.rivals.map { it.name }, actions.onAgain, actions.onOtherGame)
}

@Composable
private fun EndStat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(PaperCard).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = InkDim, fontSize = 11.sp, maxLines = 1)
    }
}
