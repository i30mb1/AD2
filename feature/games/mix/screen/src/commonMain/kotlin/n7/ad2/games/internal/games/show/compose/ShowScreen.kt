package n7.ad2.games.internal.games.show.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.games.internal.compose.BuzzOnAnswer
import n7.ad2.games.internal.compose.CircleLetter
import n7.ad2.games.internal.compose.Digits
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.Fold
import n7.ad2.games.internal.compose.LineColor
import n7.ad2.games.internal.compose.PlayerColors
import n7.ad2.games.internal.compose.PopIn
import n7.ad2.games.internal.compose.RollingNumber
import n7.ad2.games.internal.compose.ShowGold
import n7.ad2.games.internal.compose.Unfold
import n7.ad2.games.internal.compose.avatarLetter
import n7.ad2.games.internal.compose.isLying
import n7.ad2.games.internal.compose.points
import n7.ad2.games.internal.compose.pressClickable
import n7.ad2.games.internal.compose.signed
import n7.ad2.games.internal.compose.stageChange
import n7.ad2.games.internal.elapsedRealtime
import n7.ad2.games.internal.games.show.DailyPlan
import n7.ad2.games.internal.games.show.Fuse
import n7.ad2.games.internal.games.show.ShowKind
import n7.ad2.games.internal.games.show.ShowPlan
import n7.ad2.games.internal.games.show.ShowPlayer
import n7.ad2.games.internal.games.show.ShowQuestion
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.InkGood
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.internal.paper.PaperEdge
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class ShowActions(
    val onBet: () -> Unit = {},
    val onPick: (Int) -> Unit = {},
    val onTile: (Int) -> Unit = {},
    val onBuild: () -> Unit = {},
    val onBuzz: () -> Unit = {},
    val onFifty: () -> Unit = {},
    val onFreeze: () -> Unit = {},
    val onReplay: () -> Unit = {},
    val onAgain: () -> Unit = {},
    val onOtherGame: () -> Unit = {},
    val onShare: () -> Unit = {},
)

private val Burn = Color(0xFFE8743B)
private val Ice = Color(0xFF8EC9F0)

@Composable
internal fun ShowScreen(state: ShowViewModel.State, actions: ShowActions, online: Boolean, clock: () -> Long = ::elapsedRealtime) {
    BuzzOnAnswer(state.myAnswer?.correct)
    // a frame clock for the fuse: it burns between the updates of the state; read where things are drawn, not composed
    val frame = remember { mutableLongStateOf(clock()) }
    val now = { frame.longValue }
    LaunchedEffect(Unit) {
        while (true) withFrameMillis { frame.longValue = clock() }
    }
    // the play gives way to the result by a fade, not at once
    AnimatedContent(
        targetState = state,
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.color.background)
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentKey = { it.phase == ShowViewModel.State.Phase.END },
        transitionSpec = { stageChange() },
        label = "show",
    ) { shown ->
        Column(Modifier.fillMaxSize()) {
            if (shown.phase == ShowViewModel.State.Phase.END) {
                if (shown.daily) DailyEnd(shown, actions, online) else ShowEnd(shown, actions)
            } else {
                ShowPlay(shown, now, actions)
            }
        }
    }
}

@Composable
private fun ColumnScope.ShowPlay(state: ShowViewModel.State, now: () -> Long, actions: ShowActions) {
    if (isLying) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(2f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                Round(state)
                FuseOrVerdict(state, now, actions)
            }
            Stage(state, now, actions, Modifier.weight(3f))
        }
    } else {
        Round(state)
        Spacer(Modifier.height(12.dp))
        Stage(state, now, actions, Modifier.weight(1f))
        FuseOrVerdict(state, now, actions)
    }
}

/** The players and what is asked */
@Composable
private fun Round(state: ShowViewModel.State) {
    PlayersRow(state)
    Spacer(Modifier.height(16.dp))
    // a new round comes in with its title; inside a round only the stage changes
    AnimatedContent(targetState = state, contentKey = { it.match.round }, transitionSpec = { stageChange() }, label = "round") { shown ->
        Column(Modifier.fillMaxWidth().animateContentSize()) { RoundHeader(shown) }
    }
}

@Composable
private fun Stage(state: ShowViewModel.State, now: () -> Long, actions: ShowActions, modifier: Modifier) {
    AnimatedContent(targetState = state, modifier = modifier, contentKey = { it.stage() }, transitionSpec = { stageChange() }, label = "stage") { shown ->
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val question = shown.question
            when {
                shown.countdown > 0 -> Countdown(shown.countdown)
                shown.loadFailed -> Text(stringResource(Res.string.show_load_failed), color = AppTheme.color.textSecondaryColor, fontSize = 15.sp)
                question == null -> {
                    if (!shown.daily) Intro(shown, actions)
                    NextQuestion(shown, now)
                }
                else -> QuestionView(shown, question, actions)
            }
        }
    }
}

/** The fuse and the helps come with the question; after the answer the verdict is stamped in their place */
@Composable
private fun ColumnScope.FuseOrVerdict(state: ShowViewModel.State, now: () -> Long, actions: ShowActions) {
    AnimatedVisibility(visible = state.question != null, enter = Unfold, exit = Fold, label = "fuse") {
        AnimatedContent(
            targetState = state.verdict(),
            transitionSpec = { (fadeIn(tween(120)) + scaleIn(StampSpring, initialScale = 1.3f)) togetherWith fadeOut(tween(100)) using SizeTransform(clip = false) },
            label = "verdict",
        ) { verdict ->
            Column {
                Spacer(Modifier.height(10.dp))
                if (verdict == null) {
                    FuseBar(state, now)
                    // on its side the parts of the item take all the height and their button stands here
                    val build = (state.question as? ShowQuestion.Build)?.question?.takeIf { isLying }
                    if (!state.daily || build != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!state.daily) PowerUps(state, hasFifty = build == null, actions)
                            if (build != null) BuildButton(state, build, actions, Modifier.weight(1f))
                        }
                    }
                } else {
                    VerdictBanner(verdict, state, now)
                }
            }
        }
    }
}

/** What the screen says big after my answer: right, a miss, or the fuse burned before any answer */
internal enum class Verdict { RIGHT, MISS, LATE }

internal fun ShowViewModel.State.verdict(): Verdict? {
    val answer = myAnswer ?: return null
    return when {
        answer.correct -> Verdict.RIGHT
        timedOut -> Verdict.LATE
        else -> Verdict.MISS
    }
}

private val StampSpring = spring<Float>(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)
private val VerdictGreen = Color(0xFF3F7D45)
private val VerdictRed = Color(0xFFA33F36)
private val VerdictLate = Color(0xFF6B5F53)

/** After my answer, in big letters on coloured paper: right, a miss or the time out, the points, and when the next round comes */
@Composable
private fun VerdictBanner(verdict: Verdict, state: ShowViewModel.State, now: () -> Long) {
    val answer = state.myAnswer ?: return
    val shape = RoundedCornerShape(16.dp)
    val paper = when (verdict) {
        Verdict.RIGHT -> VerdictGreen
        Verdict.MISS -> VerdictRed
        Verdict.LATE -> VerdictLate
    }
    val title = when (verdict) {
        Verdict.RIGHT -> Res.string.show_verdict_right
        Verdict.MISS -> Res.string.show_verdict_miss
        Verdict.LATE -> Res.string.show_verdict_late
    }
    Column(
        Modifier
            .fillMaxWidth()
            .rotate(-1f)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(paper)
            .border(3.dp, PaperEdge, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), color = PaperEdge, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text(signed(answer.points), color = PaperEdge, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, style = Digits)
        }
        val nextAt = state.nextAt
        val waiting = waitingFor(state)
        if (nextAt == null && waiting.isNotEmpty()) {
            Text(stringResource(Res.string.show_waiting, waiting.joinToString()), color = PaperEdge.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        } else {
            val left = { if (nextAt == null) 0L else (nextAt - now()).coerceAtLeast(0) }
            val seconds by remember(left) { derivedStateOf { secondsOf(left()) } }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PaperBar({ left().toFloat() / ShowViewModel.REVEAL_MS }, track = Color.Black.copy(alpha = 0.18f), fill = PaperEdge, modifier = Modifier.weight(1f))
                Text(stringResource(Res.string.show_next_in, seconds), color = PaperEdge.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.Bold, style = Digits)
            }
        }
    }
}

/** The others who have not answered this round yet */
private fun waitingFor(state: ShowViewModel.State): List<String> =
    state.match.players.filter { it.id != state.meId && it.id !in state.match.gone && state.match.answerOf(it.id) == null }.map { it.name }

/** Between the rounds: when the question comes, then that it is still on its way */
@Composable
private fun NextQuestion(state: ShowViewModel.State, now: () -> Long) {
    val endsAt = state.introEndsAt ?: return
    val left = { (endsAt - now()).coerceAtLeast(0) }
    val seconds by remember(left) { derivedStateOf { secondsOf(left()) } }
    val total = if (state.daily) ShowViewModel.DAILY_INTRO_MS else ShowViewModel.INTRO_MS
    val text = when {
        seconds > 0 -> stringResource(Res.string.show_question_in, seconds)
        state.match.current.kind == ShowKind.VOICE -> stringResource(Res.string.show_loading_voice)
        else -> stringResource(Res.string.show_loading_question)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppTheme.color.surface).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, color = AppTheme.color.textColor, fontSize = 15.sp, fontWeight = FontWeight.Bold, style = Digits)
        if (seconds > 0) PaperBar({ 1f - left().toFloat() / total }, track = LineColor, fill = ShowGold) else LoadingBar()
    }
}

/** A thin rounded bar filled to [fraction] */
@Composable
private fun PaperBar(fraction: () -> Float, track: Color, fill: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = radius)
        val width = size.width * fraction().coerceIn(0f, 1f)
        if (width > 0f) drawRoundRect(fill, size = Size(width, size.height), cornerRadius = radius)
    }
}

/** Still loading: a gold piece runs to and fro along the bar */
@Composable
private fun LoadingBar() {
    val run by rememberInfiniteTransition(label = "loading").animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "loading run")
    Canvas(Modifier.fillMaxWidth().height(6.dp)) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(LineColor, cornerRadius = radius)
        val piece = size.width * 0.3f
        drawRoundRect(ShowGold, topLeft = Offset((size.width - piece) * run, 0f), size = Size(piece, size.height), cornerRadius = radius)
    }
}

private fun secondsOf(ms: Long): Int = ((ms + 999) / 1000).toInt()

/** What the middle of the show is busy with: a new stage fades in, the answers inside one do not */
internal data class ShowStage(val kind: Kind, val round: Int) {
    enum class Kind { COUNTDOWN, FAILED, INTRO, QUESTION }
}

internal fun ShowViewModel.State.stage(): ShowStage = ShowStage(
    kind = when {
        countdown > 0 -> ShowStage.Kind.COUNTDOWN
        loadFailed -> ShowStage.Kind.FAILED
        question == null -> ShowStage.Kind.INTRO
        else -> ShowStage.Kind.QUESTION
    },
    round = match.round,
)

/** Everyone in the show: the score so far and whether they answered this round */
@Composable
private fun PlayersRow(state: ShowViewModel.State) {
    val match = state.match
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        match.players.forEachIndexed { index, player ->
            val chipModifier = if (match.players.size > 1) Modifier.weight(1f) else Modifier.widthIn(min = 120.dp)
            PlayerChip(player, index, state, chipModifier)
        }
        if (match.players.size == 1) {
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(
                    when {
                        state.daily -> Res.string.daily
                        state.mode == GameMode.SOLO -> Res.string.games_mode_solo
                        else -> Res.string.games_mode_coop
                    },
                ),
                color = DimColor,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

@Composable
private fun PlayerChip(player: ShowPlayer, index: Int, state: ShowViewModel.State, modifier: Modifier) {
    val match = state.match
    val isMe = player.id == state.meId
    val asking = state.phase == ShowViewModel.State.Phase.QUESTION || state.phase == ShowViewModel.State.Phase.REVEAL
    val (status, statusColor) = when {
        player.id in match.gone -> stringResource(Res.string.show_status_left) to InkDim
        !asking -> null to InkDim
        match.answerOf(player.id) != null -> stringResource(if (isMe) Res.string.show_status_answered_me else Res.string.show_status_answered) to InkGood
        else -> stringResource(if (isMe) Res.string.show_status_thinking_me else Res.string.show_status_thinking) to InkDim
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .shadow(3.dp, shape)
            .clip(shape)
            .background(PaperCard)
            .border(3.dp, if (isMe) ShowGold else PaperEdge, shape)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(PlayerColors[index % PlayerColors.size]), contentAlignment = Alignment.Center) {
            CircleLetter(avatarLetter(player.name), Color.White, 12.sp, circle = 26.dp)
        }
        Text(if (isMe) stringResource(Res.string.show_you) else player.name, color = InkDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        RollingNumber(match.score(player.id)) { Text(it, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, style = Digits) }
        Crossfade(targetState = status.orEmpty() to statusColor, label = "status") { (text, color) -> Text(text, color = color, fontSize = 10.sp, maxLines = 1) }
    }
}

/** The round number, the bet and what the round asks */
@Composable
private fun RoundHeader(state: ShowViewModel.State) {
    val round = state.match.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = when {
                round.final -> stringResource(Res.string.show_final)
                state.daily -> stringResource(Res.string.daily_question, round.index + 1, DailyPlan.QUESTIONS)
                else -> stringResource(Res.string.show_round, round.index + 1, ShowPlan.ROUNDS)
            },
            color = if (round.final) ShowGold else DimColor,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            // the bet beside it is not broken in two
            modifier = Modifier.weight(1f, fill = false),
        )
        AnimatedVisibility(visible = state.bet, enter = PopIn, exit = fadeOut(), label = "bet") {
            Text(
                stringResource(Res.string.show_bet_chip),
                color = Ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ShowGold).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
    Text(stringResource(round.kind.title()), color = AppTheme.color.textColor, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
    val question = state.question
    val hint = when {
        round.final -> stringResource(Res.string.show_hint_final)
        question is ShowQuestion.Pick && question.kind == ShowKind.MANA -> stringResource(Res.string.show_hint_mana, question.spellLevel)
        else -> stringResource(round.kind.hint())
    }
    Text(hint, color = AppTheme.color.textSecondaryColor, fontSize = 13.sp, lineHeight = 17.sp)
}

/** Before the question: the kind of the round, the bet; the question loads meanwhile */
@Composable
private fun Intro(state: ShowViewModel.State, actions: ShowActions) {
    val round = state.match.current
    Spacer(Modifier.height(8.dp))
    if (round.final) {
        PaperPanel {
            Text(stringResource(Res.string.show_final_rules), color = Ink, fontSize = 15.sp, lineHeight = 21.sp)
        }
        return
    }
    val enabled = !state.betUsed
    val shape = RoundedCornerShape(16.dp)
    val paper by animateColorAsState(if (state.bet) ShowGold else PaperCard, label = "bet")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(enabled = enabled, role = Role.Switch, onClick = actions.onBet)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(paper)
            .border(3.dp, PaperEdge, shape)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.show_bet), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            BetTick(state.bet)
        }
        Text(stringResource(if (enabled) Res.string.show_bet_hint else Res.string.show_bet_used), color = Ink.copy(alpha = 0.75f), fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** The tick of the bet pops in; its place is kept so the card does not grow */
@Composable
private fun BetTick(visible: Boolean) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible = visible, enter = PopIn, exit = fadeOut(), label = "tick") {
            CircleLetter("✓", Ink, 20.sp, circle = 32.dp, FontWeight.ExtraBold)
        }
    }
}

@Composable
internal fun PaperPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .clip(shape)
            .background(PaperCard)
            .border(3.dp, PaperEdge, shape)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun Countdown(seconds: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(Res.string.game_starts_in), color = AppTheme.color.textSecondaryColor, fontSize = 14.sp)
            AnimatedContent(targetState = seconds, transitionSpec = { PopIn togetherWith fadeOut(tween(120)) }, label = "countdown") {
                Text("$it", color = AppTheme.color.textColor, fontSize = 72.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/** A burning rope: the fire eats it from the right, a freeze turns it blue; after «Я первый» - the time for the answer */
@Composable
private fun FuseBar(state: ShowViewModel.State, now: () -> Long) {
    val fuse: Fuse = state.answerFuse ?: state.fuse ?: return
    val seconds by remember(fuse, now) { derivedStateOf { secondsOf(fuse.left(now())) } }
    val frozen by remember(fuse, now) { derivedStateOf { fuse.isFrozen(now()) } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.weight(1f).height(14.dp)) {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(LineColor, cornerRadius = radius)
            val share = fuse.share(now())
            if (share > 0f) {
                val width = size.width * share
                drawRoundRect(
                    brush = if (frozen) Brush.horizontalGradient(listOf(Ice, Color.White)) else Brush.horizontalGradient(listOf(ShowGold, Burn)),
                    size = Size(width, size.height),
                    cornerRadius = radius,
                )
                drawCircle(if (frozen) Color.White else Color(0xFFFFE08A), radius = size.height * 0.75f, center = Offset(width, size.height / 2))
            }
        }
        val label = when {
            frozen -> stringResource(Res.string.show_fuse_frozen)
            state.answerFuse != null -> stringResource(Res.string.show_answer_fuse, seconds)
            else -> stringResource(Res.string.show_fuse, seconds)
        }
        Text(label, color = AppTheme.color.textSecondaryColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, style = Digits)
    }
}

/** 50 на 50 and the freeze, once a show each */
@Composable
private fun RowScope.PowerUps(state: ShowViewModel.State, hasFifty: Boolean, actions: ShowActions) {
    val question = state.question
    val open = state.phase == ShowViewModel.State.Phase.QUESTION && state.myAnswer == null
    val fiftyFits = question is ShowQuestion.Pick && state.canAnswer
    if (hasFifty) PowerUp(stringResource(Res.string.show_fifty, if (state.fiftyUsed) 0 else 1), enabled = open && fiftyFits && !state.fiftyUsed, Modifier.weight(1f), actions.onFifty)
    PowerUp(stringResource(Res.string.show_freeze, if (state.freezeUsed) 0 else 1), enabled = open && !state.freezeUsed, Modifier.weight(1f), actions.onFreeze)
}

@Composable
private fun PowerUp(text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val paper by animateColorAsState(if (enabled) PaperCard else Color.Transparent, label = "power")
    val edge by animateColorAsState(if (enabled) PaperEdge else LineColor, label = "power edge")
    val ink by animateColorAsState(if (enabled) Ink else DimColor, label = "power ink")
    BasicText(
        text = text,
        style = LocalTextStyle.current.merge(color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        maxLines = 1,
        autoSize = FittingLetters(smallest = 9.sp, largest = 14.sp),
        modifier = modifier
            .pressClickable(enabled = enabled, onClick = onClick)
            .clip(shape)
            .background(paper)
            .border(1.dp, edge, shape)
            .padding(horizontal = 6.dp, vertical = 12.dp),
    )
}

private fun ShowKind.title(): StringResource = when (this) {
    ShowKind.MANA -> Res.string.show_kind_mana
    ShowKind.HERO -> Res.string.show_kind_hero
    ShowKind.VOICE -> Res.string.show_kind_voice
    ShowKind.COMPARE -> Res.string.show_kind_compare
    ShowKind.BUILD -> Res.string.show_kind_build
}

private fun ShowKind.hint(): StringResource = when (this) {
    ShowKind.MANA -> Res.string.show_hint_mana_intro
    ShowKind.HERO -> Res.string.show_hint_hero
    ShowKind.VOICE -> Res.string.show_hint_voice
    ShowKind.COMPARE -> Res.string.show_hint_compare
    ShowKind.BUILD -> Res.string.show_hint_build
}
