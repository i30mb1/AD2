package n7.ad2.games.internal.games.show.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import n7.ad2.games.internal.compose.signed
import n7.ad2.games.internal.games.show.RoundAnswer
import n7.ad2.games.internal.games.show.ShowKind
import n7.ad2.games.internal.games.show.ShowMatch
import n7.ad2.games.internal.games.show.ShowRound
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.paper.InkBad
import n7.ad2.games.internal.paper.InkGood
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The result: the places, how each of my rounds went, a record */
@Composable
internal fun ColumnScope.ShowEnd(state: ShowViewModel.State, actions: ShowActions) {
    val match = state.match
    val mine = match.score(state.meId)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(title(state)), color = AppTheme.color.textColor, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        val total = if (state.mode == GameMode.COOP) match.teamScore() else mine
        Text(stringResource(Res.string.show_points, points(total)), color = ShowGold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        XpLine(state.xp)
        if (match.players.size > 1) Standings(state)
        Rounds(match, state.meId)
        if (match.peerLeft) Text(stringResource(Res.string.end_peer_left), color = DimColor, fontSize = 13.sp)
        EndRecord(state.record, state.mode)
    }
    Spacer(Modifier.height(12.dp))
    EndActions(match.players.filter { it.id != state.meId }.map { it.name }, actions.onAgain, actions.onOtherGame)
}

private fun title(state: ShowViewModel.State): StringResource {
    val match = state.match
    if (state.mode != GameMode.VERSUS) return Res.string.show_end_title
    val mine = match.score(state.meId)
    val best = match.players.filter { it.id != state.meId }.maxOfOrNull { match.score(it.id) } ?: return Res.string.show_end_title
    return when {
        mine > best -> Res.string.end_win
        mine < best -> Res.string.end_lose
        else -> Res.string.end_draw
    }
}

@Composable
private fun Standings(state: ShowViewModel.State) {
    val match = state.match
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        match.standings().forEachIndexed { place, player ->
            val color = PlayerColors[match.players.indexOf(player) % PlayerColors.size]
            StandingRow(place + 1, player.name, match.score(player.id), isMe = player.id == state.meId, color)
        }
    }
}

/** A cell per round: what it asked, right or not, the points */
@Composable
private fun Rounds(match: ShowMatch, meId: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        match.rounds.forEach { round ->
            val answer = match.answerOf(meId, round.index)
            RoundCell(round, answer, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun RoundCell(round: ShowRound, answer: RoundAnswer?, modifier: Modifier) {
    val color = when {
        answer == null -> AppTheme.color.surface
        answer.correct -> InkGood
        answer.points < 0 -> InkBad
        else -> Color(0xFF5B5148)
    }
    Column(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(color).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(if (round.final) Res.string.show_short_final else round.kind.short()), color = Color.White, fontSize = 10.sp, maxLines = 1)
        Text(answer?.let { signed(it.points) } ?: "—", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun ShowKind.short(): StringResource = when (this) {
    ShowKind.MANA -> Res.string.show_short_mana
    ShowKind.HERO -> Res.string.show_short_hero
    ShowKind.VOICE -> Res.string.show_short_voice
    ShowKind.COMPARE -> Res.string.show_short_compare
    ShowKind.BUILD -> Res.string.show_short_build
}
