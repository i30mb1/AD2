package n7.ad2.games.internal.games.xo.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.BackHandler
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.games.internal.compose.Buzz
import n7.ad2.games.internal.compose.BuzzOnIncrease
import n7.ad2.games.internal.compose.CircleLetter
import n7.ad2.games.internal.compose.Fold
import n7.ad2.games.internal.compose.RollingNumber
import n7.ad2.games.internal.compose.Unfold
import n7.ad2.games.internal.compose.isLying
import n7.ad2.games.internal.compose.pressClickable
import n7.ad2.games.internal.compose.stageChange
import n7.ad2.games.internal.games.xo.Mark
import n7.ad2.games.internal.games.xo.XoMove
import n7.ad2.games.internal.games.xo.XoViewModel
import n7.ad2.games.internal.games.xo.XoViewModel.DrawOffer
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkBad
import n7.ad2.games.internal.paper.InkGood
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class XoActions(
    val onMove: (XoMove) -> Unit = {},
    val onOfferDraw: () -> Unit = {},
    val onAcceptDraw: () -> Unit = {},
    val onDeclineDraw: () -> Unit = {},
    val onResign: () -> Unit = {},
    val onAgain: () -> Unit = {},
    val onOtherGame: () -> Unit = {},
)

internal val XoLight = Color(0xFFF4EEE3)
internal val XoLightDim = Color(0xFFC9C2B6)
private val DarkCard = Color(0xFF2F3136)
private val Outline = Color(0xFF6B5F53)
private val Warn = Color(0xFFE58C80)

@Composable
internal fun XoScreen(state: XoViewModel.State, actions: XoActions) {
    BuzzOnIncrease(state.game.taken(state.myMark), Buzz.GOOD)
    BuzzOnIncrease(state.game.taken(state.myMark.other), Buzz.BAD)
    var zoomed by rememberSaveable { mutableStateOf<Int?>(null) }
    // a zoomed board stays only while I can move there
    val zoom = zoomed?.takeIf { state.myTurn && state.game.isPlayable(it) }
    BackHandler(enabled = zoom != null) { zoomed = null }
    val field = @Composable { modifier: Modifier ->
        XoField(
            state = state,
            zoom = zoom,
            onZoom = { zoomed = it },
            onMove = { move ->
                zoomed = null
                actions.onMove(move)
            },
            modifier = modifier,
        )
    }
    val words = @Composable { side: Dp, modifier: Modifier ->
        Words(state, actions, zoomed = zoom != null && !isPlayedDirectly(side), canZoom = !isPlayedDirectly(side), onBack = { zoomed = null }, modifier)
    }
    val isLying = isLying
    BoxWithConstraints(Modifier.fillMaxSize().background(AppTheme.color.background).systemBarsPadding().padding(12.dp)) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        // a half of a split screen has no place for everything, there the words give way
        val smallest = minOf(maxWidth, maxHeight) / 2
        if (isLying) {
            val side = minOf(maxHeight, maxOf(maxWidth - WordsWidth * fontScale, smallest))
            val hasRule = maxHeight >= LyingWordsHeight * fontScale
            val hasTitle = maxHeight >= (if (state.result == null) LyingButtonsHeight else LyingResultHeight) * fontScale
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
                field(Modifier.size(side))
                Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(14.dp)) {
                    Top(state, hasRule, hasTitle)
                    words(side, Modifier.weight(1f))
                }
            }
        } else {
            val side = minOf(maxWidth, maxOf(maxHeight - WordsHeight * fontScale, smallest))
            // at the end the field steps back smoothly to give room to the result
            val share by animateFloatAsState(if (state.result != null) 0.72f else 1f, spring(stiffness = Spring.StiffnessLow), label = "field")
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                Top(state, hasRule = true, hasTitle = true)
                field(Modifier.size(side * share))
                words(side, Modifier.weight(1f))
            }
        }
    }
}

/** What the words take beside the field and over and under it: the field gets the rest. */
private val WordsWidth = 360.dp
private val WordsHeight = 306.dp

/** All the words with the rule and the button, one under another */
private val LyingWordsHeight = 310.dp

/** The same without the rule, and with the result: where even this has no place the title gives way */
private val LyingButtonsHeight = 240.dp
private val LyingResultHeight = 270.dp

@Composable
private fun ColumnScope.Top(state: XoViewModel.State, hasRule: Boolean, hasTitle: Boolean) {
    AnimatedVisibility(visible = hasTitle, enter = Unfold, exit = Fold, label = "title") { Header() }
    Players(state)
    // an offered draw is higher than the buttons and takes the place of the rule
    AnimatedVisibility(visible = hasRule && state.result == null && state.drawOffer != DrawOffer.RECEIVED, enter = Unfold, exit = Fold, label = "rule") {
        Text(stringResource(Res.string.xo_rule), color = XoLightDim, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp))
    }
}

/** Whose move it is and the buttons, at the end - the result */
@Composable
private fun Words(state: XoViewModel.State, actions: XoActions, zoomed: Boolean, canZoom: Boolean, onBack: () -> Unit, modifier: Modifier) {
    AnimatedContent(targetState = state, modifier = modifier, contentKey = { it.result != null }, transitionSpec = { stageChange() }, label = "xo") { shown ->
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (shown.result != null) {
                XoEnd(shown, actions)
            } else {
                Status(shown, zoomed, canZoom, onBack)
                Spacer(Modifier.weight(1f))
                Bottom(shown, actions)
            }
        }
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OneLine(stringResource(Res.string.xo), XoLight, smallest = 10.sp, largest = 20.sp, FontWeight.ExtraBold, Modifier.weight(1f))
        Text(stringResource(Res.string.xo_sides), color = XoLightDim, fontSize = 12.sp)
    }
}

/** Me on paper, the opponent on the dark card; the one to move is ringed in gold, the boards taken in the middle */
@Composable
private fun Players(state: XoViewModel.State) {
    val game = state.game
    val peerMark = state.myMark.other
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PlayerCard(
            name = stringResource(if (state.myTurn) Res.string.xo_you_move else Res.string.show_you),
            mark = state.myMark,
            paper = true,
            active = state.result == null && game.turn == state.myMark,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            RollingNumber(game.taken(state.myMark), format = Int::toString) { Text(it, color = XoLight, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
            Text(" : ", color = XoLight, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            RollingNumber(game.taken(peerMark), format = Int::toString) { Text(it, color = XoLight, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
        }
        PlayerCard(
            name = state.peerName ?: stringResource(Res.string.xo_bot),
            mark = peerMark,
            paper = false,
            active = state.result == null && game.turn == peerMark,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PlayerCard(name: String, mark: Mark, paper: Boolean, active: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val side = stringResource(if (mark == Mark.X) Res.string.xo_side_x else Res.string.xo_side_o)
    val sideColor = when {
        !paper -> mark.color()
        mark == Mark.X -> InkGood
        else -> InkBad
    }
    // the move passes from one card to the other: the gold edge fades over
    val edge by animateColorAsState(if (active) XoGold else XoGold.copy(alpha = 0f), label = "turn")
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (paper) PaperCard else DarkCard)
            .border(3.dp, edge, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (paper) Alignment.Start else Alignment.End),
    ) {
        if (paper) MarkAvatar(mark)
        // the words give way to the avatar, not the other way round
        Column(Modifier.weight(1f, fill = false), horizontalAlignment = if (paper) Alignment.Start else Alignment.End) {
            // whose move it is on my card is always read whole, a long name of the opponent ends with dots before it gets too small
            OneLine(name, if (paper) Ink else XoLight, smallest = if (paper) 5.sp else 11.sp, largest = 13.sp)
            OneLine(side, sideColor, smallest = 5.sp, largest = 11.sp)
        }
        if (!paper) MarkAvatar(mark)
    }
}

/** Words that get smaller before they are cut */
@Composable
private fun OneLine(text: String, color: Color, smallest: TextUnit, largest: TextUnit, fontWeight: FontWeight = FontWeight.Bold, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        style = LocalTextStyle.current.merge(color = color, fontWeight = fontWeight),
        modifier = modifier,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        autoSize = FittingLetters(smallest = smallest, largest = largest),
    )
}

@Composable
private fun MarkAvatar(mark: Mark) {
    Box(Modifier.size(32.dp).clip(CircleShape).background(if (mark == Mark.X) InkGood else InkBad), contentAlignment = Alignment.Center) {
        CircleLetter(mark.name, Color.White, 15.sp, circle = 32.dp, FontWeight.ExtraBold)
    }
}

/** Whose move and where; under it how to zoom a board in or back to the field */
@Composable
private fun Status(state: XoViewModel.State, zoomed: Boolean, canZoom: Boolean, onBack: () -> Unit) {
    val game = state.game
    val peer = state.peerName
    val text = when {
        !state.peerReady -> stringResource(Res.string.xo_waiting, peer.orEmpty())
        state.myTurn -> game.target?.let { stringResource(Res.string.xo_your_move_board, stringResource(BOARD_NAMES[it])) } ?: stringResource(Res.string.xo_your_move_any)
        peer == null -> stringResource(Res.string.xo_bot_thinking)
        else -> stringResource(Res.string.xo_peer_move, peer)
    }
    Column(Modifier.fillMaxWidth().animateContentSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Crossfade(targetState = text, label = "status") { Text(it, color = XoLight, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
        when {
            zoomed -> Text(
                text = stringResource(Res.string.xo_back_to_field),
                color = XoGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.pressClickable(onClick = onBack).clip(RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
            canZoom && state.myTurn && state.drawOffer != DrawOffer.RECEIVED -> Text(stringResource(Res.string.xo_zoom_hint), color = XoLightDim, fontSize = 12.sp)
        }
    }
}

/** A draw offered to me unfolds in place of my buttons and folds back */
@Composable
private fun Bottom(state: XoViewModel.State, actions: XoActions) {
    AnimatedContent(targetState = state, contentKey = { it.drawOffer == DrawOffer.RECEIVED }, transitionSpec = { stageChange() }, label = "offer") { shown ->
        Controls(shown, actions)
    }
}

/** A draw offered to me, or my buttons: offer a draw (over the network) and resign */
@Composable
private fun Controls(state: XoViewModel.State, actions: XoActions) {
    if (state.drawOffer == DrawOffer.RECEIVED) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PaperCard).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(Res.string.xo_draw_offered, state.peerName.orEmpty()), color = Ink, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                XoButton(stringResource(Res.string.xo_accept), filled = true, Modifier.weight(1f), onClick = actions.onAcceptDraw)
                XoButton(stringResource(Res.string.xo_decline), filled = false, Modifier.weight(1f), dark = true, onClick = actions.onDeclineDraw)
            }
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.mode != GameMode.SOLO) {
            val draw = when (state.drawOffer) {
                DrawOffer.SENT -> Res.string.xo_draw_sent
                DrawOffer.DECLINED -> Res.string.xo_draw_declined
                else -> Res.string.xo_offer_draw
            }
            XoButton(stringResource(draw), filled = true, Modifier.weight(1f), enabled = state.drawOffer == null && state.peerReady, onClick = actions.onOfferDraw)
        }
        XoButton(stringResource(if (state.confirmResign) Res.string.xo_resign_sure else Res.string.xo_resign), filled = false, Modifier.weight(1f), warn = state.confirmResign, onClick = actions.onResign)
    }
}

@Composable
private fun XoButton(text: String, filled: Boolean, modifier: Modifier, enabled: Boolean = true, dark: Boolean = false, warn: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .pressClickable(enabled = enabled, onClick = onClick)
            .clip(shape)
            .then(if (filled) Modifier.background(DarkCard) else Modifier.border(1.dp, if (warn) Warn else Outline, shape))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val color = when {
            warn -> Warn
            dark -> Ink
            filled -> XoLight
            else -> XoLightDim
        }
        Text(text, color = if (enabled) color else color.copy(alpha = 0.6f), fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3)
    }
}
