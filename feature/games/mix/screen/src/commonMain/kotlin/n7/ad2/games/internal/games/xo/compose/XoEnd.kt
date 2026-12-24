package n7.ad2.games.internal.games.xo.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.EndActions
import n7.ad2.games.internal.compose.EndRecord
import n7.ad2.games.internal.compose.XpLine
import n7.ad2.games.internal.games.xo.XoResult
import n7.ad2.games.internal.games.xo.XoViewModel
import n7.ad2.games.resources.*
import org.jetbrains.compose.resources.stringResource

/** The game is over: who won and how, wins in a row and the record */
@Composable
internal fun ColumnScope.XoEnd(state: XoViewModel.State, actions: XoActions) {
    val result = state.result ?: return
    val title = when (result.winner) {
        null -> Res.string.end_draw
        state.myMark -> Res.string.end_win
        else -> Res.string.end_lose
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), color = AppTheme.color.textColor, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(reason(state, result), color = XoLightDim, fontSize = 14.sp)
        if (state.streak > 0) Text(stringResource(Res.string.xo_streak, state.streak), color = XoGold, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        XpLine(state.xp)
        EndRecord(state.record, state.mode)
    }
    EndActions(listOfNotNull(state.peerName), actions.onAgain, actions.onOtherGame)
}

@Composable
private fun reason(state: XoViewModel.State, result: XoResult): String = when (result.reason) {
    XoResult.Reason.LINE -> stringResource(Res.string.xo_end_line)
    XoResult.Reason.BOARDS -> stringResource(Res.string.xo_end_boards, state.game.taken(state.myMark), state.game.taken(state.myMark.other))
    XoResult.Reason.FULL -> stringResource(Res.string.xo_end_full)
    XoResult.Reason.RESIGN -> stringResource(if (result.winner == state.myMark) Res.string.xo_end_resigned_peer else Res.string.xo_end_resigned_me)
    XoResult.Reason.AGREED -> stringResource(Res.string.xo_end_agreed)
    XoResult.Reason.LEFT -> stringResource(Res.string.end_peer_left)
}
