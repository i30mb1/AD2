package n7.ad2.games.internal.games.invoker.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.Appear
import n7.ad2.games.internal.compose.Buzz
import n7.ad2.games.internal.compose.BuzzOnIncrease
import n7.ad2.games.internal.compose.Digits
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.GamePicture
import n7.ad2.games.internal.compose.PopIn
import n7.ad2.games.internal.compose.RollingNumber
import n7.ad2.games.internal.compose.ShowGold
import n7.ad2.games.internal.compose.isLarge
import n7.ad2.games.internal.compose.isLying
import n7.ad2.games.internal.compose.isTight
import n7.ad2.games.internal.compose.minutes
import n7.ad2.games.internal.compose.points
import n7.ad2.games.internal.compose.pressClickable
import n7.ad2.games.internal.compose.pressScale
import n7.ad2.games.internal.compose.stageChange
import n7.ad2.games.internal.games.invoker.INVOKE_IMAGE
import n7.ad2.games.internal.games.invoker.InvokerRun
import n7.ad2.games.internal.games.invoker.InvokerViewModel
import n7.ad2.games.internal.games.invoker.Orb
import n7.ad2.games.internal.games.invoker.OrbsDiff
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.internal.paper.PaperEdge
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class InvokerActions(
    val onOrb: (Orb) -> Unit = {},
    val onInvoke: () -> Unit = {},
    val onHint: () -> Unit = {},
    val onAgain: () -> Unit = {},
    val onOtherGame: () -> Unit = {},
)

private val Light = Color(0xFFF4EEE3)
private val LightDim = Color(0xFFC9C2B6)
private val WrongRing = Color(0xFFA33F36)
private val WrongText = Color(0xFFE58C80)

@Composable
internal fun InvokerScreen(state: InvokerViewModel.State, elapsedMs: () -> Long, countdown: () -> Int, actions: InvokerActions) {
    BuzzOnIncrease(state.run.invoked, Buzz.GOOD)
    BuzzOnIncrease(state.run.mistakes, Buzz.BAD)
    // the minute gives way to the result by a fade, not at once
    AnimatedContent(
        targetState = state,
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.color.background)
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentKey = { it.phase },
        transitionSpec = { stageChange() },
        label = "invoker",
    ) { shown ->
        Column(Modifier.fillMaxSize()) {
            if (shown.phase == InvokerViewModel.State.Phase.END) {
                InvokerEnd(shown, actions)
            } else {
                InvokerPlay(shown, elapsedMs, countdown, actions)
            }
        }
    }
}

@Composable
private fun ColumnScope.InvokerPlay(state: InvokerViewModel.State, elapsedMs: () -> Long, countdown: () -> Int, actions: InvokerActions) {
    // the time left and the countdown in whole seconds: the screen changes once a second, not every frame
    var secondsLeft by remember { mutableIntStateOf(secondsLeft(elapsedMs())) }
    var secondsToStart by remember { mutableIntStateOf(countdown()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis {
                secondsLeft = secondsLeft(elapsedMs())
                secondsToStart = countdown()
            }
        }
    }
    // a keyboard plays too: Q, W, E and R as in the game
    val focus = remember { FocusRequester() }
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val run = state.run
    // the card gives its height to the rest: on a low phone the picture on it gets smaller, the keys stay whole
    val card: @Composable ColumnScope.() -> Unit = {
        Header(state, secondsLeft)
        Box(Modifier.weight(1f, fill = false)) {
            TargetCard(run, actions)
            // the countdown lies over the card and fades away when the minute starts
            Appear(visible = secondsToStart > 0, modifier = Modifier.matchParentSize(), enter = fadeIn()) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(PaperCard.copy(alpha = 0.92f)).padding(top = 40.dp), contentAlignment = Alignment.TopCenter) {
                    AnimatedContent(targetState = secondsToStart, transitionSpec = { PopIn togetherWith fadeOut(tween(120)) }, label = "countdown") {
                        Text("$it", color = Ink, fontSize = 72.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
    Box(
        Modifier
            .weight(1f)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.Q -> currentActions.onOrb(Orb.QUAS)
                    Key.W -> currentActions.onOrb(Orb.WEX)
                    Key.E -> currentActions.onOrb(Orb.EXORT)
                    Key.R -> currentActions.onInvoke()
                    else -> return@onKeyEvent false
                }
                true
            },
    ) {
        val isLarge = isLarge
        val gap = if (isTight) 10.dp else 18.dp
        if (isLying) {
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(18.dp)) { card() }
                Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.SpaceBetween) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        NextRow(run)
                        if (!isLarge) OrbsNow(run)
                    }
                    if (isLarge) OrbsNow(run)
                    Buttons(actions)
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f, fill = false), Arrangement.spacedBy(gap)) {
                    card()
                    NextRow(run)
                    if (!isLarge) OrbsNow(run)
                }
                // a large screen has a place for the orbs in the middle, between the card and the keys
                if (isLarge) OrbsNow(run)
                Buttons(actions, Modifier.padding(top = gap))
            }
        }
    }
}

private fun secondsLeft(elapsedMs: Long): Int = (((InvokerViewModel.RUN_MS - elapsedMs.coerceAtLeast(0)).coerceAtLeast(0) + 999) / 1000).toInt()

/** The title, the score, the streak with the time left; over the network the team score or the best of the others */
@Composable
private fun Header(state: InvokerViewModel.State, seconds: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.invoker), color = Light, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            val leader = state.leader
            if (leader != null) {
                val label = when {
                    state.mode == GameMode.COOP -> stringResource(Res.string.invoker_team, points(state.teamScore))
                    state.rivals.size == 1 -> "${leader.name} · ${points(leader.score)}"
                    else -> stringResource(Res.string.invoker_leader, leader.name, points(leader.score))
                }
                Text(label, color = LightDim, fontSize = 12.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            RollingNumber(state.run.score) { Text(it, color = Light, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, style = Digits) }
            Text(stringResource(Res.string.invoker_streak, state.run.streak, minutes(seconds.toLong())), color = LightDim, fontSize = 11.sp, style = Digits)
        }
    }
}

/** The spell to invoke; the recipe opens on a tap for half the points */
@Composable
private fun TargetCard(run: InvokerRun, actions: InvokerActions) {
    val spell = run.target
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .rotate(0.6f)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(PaperCard)
            .border(3.dp, PaperEdge, shape)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.invoker_assemble), color = InkDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        // an invoked spell leaves to the left and the next one comes from the right, as cards on a table
        AnimatedContent(
            targetState = run.invoked to spell,
            modifier = Modifier.weight(1f, fill = false),
            contentKey = { it.first },
            transitionSpec = {
                (slideInHorizontally(tween(200)) { it / 3 } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(160)) { -it / 3 } + fadeOut(tween(160)))
            },
            label = "spell",
        ) { (_, shown) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    // a dot tells nothing, the name is enough there
                    if (maxHeight >= 24.dp) GamePicture(
                        source = shown.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(minOf(maxHeight, if (isLarge) 240.dp else 104.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .border(3.dp, PaperEdge, RoundedCornerShape(14.dp)),
                    )
                }
                Text(shown.title, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Crossfade(targetState = run.hinted, label = "hint") { hinted ->
            if (hinted) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.alpha(0.7f)) {
                    spell.orbs.forEach { orb -> OrbImage(orb, 22.dp) }
                }
            } else {
                Text(
                    stringResource(Res.string.invoker_hint),
                    color = InkDim,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.pressClickable(onClick = actions.onHint).clip(RoundedCornerShape(8.dp)).padding(8.dp),
                )
            }
        }
    }
}

/** The next spells get smaller and fainter; the points of the last spell on the right */
@Composable
private fun NextRow(run: InvokerRun) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.invoker_next), color = LightDim, fontSize = 12.sp)
        run.next.forEachIndexed { index, spell ->
            GamePicture(
                source = spell.imageUrl,
                contentDescription = spell.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp - 4.dp * index).alpha(1f - 0.18f * index).clip(RoundedCornerShape(8.dp)),
            )
        }
        Spacer(Modifier.weight(1f))
        // the points of every spell float up anew
        AnimatedContent(
            targetState = run.invoked to run.lastPoints,
            contentKey = { it.first },
            transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
            label = "points",
        ) { (_, gained) -> Text(gained?.let { "+$it" }.orEmpty(), color = Color(0xFFF3C969), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

/** The orbs now; after a wrong invoke the ones that do not belong are ringed red and the missing ones are named */
@Composable
private fun OrbsNow(run: InvokerRun) {
    val size = if (isLarge) 88.dp else 58.dp
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.invoker_orbs), color = LightDim, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(3) { index ->
                val orb = run.orbs.getOrNull(index)
                val ring by animateColorAsState(
                    when {
                        orb == null -> DimColor.copy(alpha = 0.4f)
                        run.wrong?.extra?.contains(index) == true -> WrongRing
                        else -> PaperEdge
                    },
                    label = "orb ring",
                )
                Box(Modifier.size(size).shadow(4.dp, CircleShape).clip(CircleShape).background(Color(0xFF2F3136)).border(3.dp, ring, CircleShape)) {
                    // a pushed orb pops into its place
                    AnimatedContent(targetState = orb, transitionSpec = { PopIn togetherWith fadeOut(tween(90)) }, label = "orb") { inPlace ->
                        if (inPlace != null) OrbImage(inPlace, size) else Spacer(Modifier.size(size))
                    }
                }
            }
        }
        val wrong = run.wrong
        Text(wrong?.let { missingText(it) }.orEmpty(), color = WrongText, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun missingText(wrong: OrbsDiff): String = when (wrong.missing.size) {
    0 -> ""
    1 -> stringResource(Res.string.invoker_need_one, wrong.missing.single().title)
    else -> stringResource(Res.string.invoker_need, wrong.missing.joinToString { it.title })
}

@Composable
private fun OrbImage(orb: Orb, size: Dp) {
    GamePicture(source = orb.imageUrl, contentDescription = orb.title, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape))
}

/** Q W E add orbs, R invokes; a touch counts at once, without waiting for the finger to go up */
@Composable
private fun Buttons(actions: InvokerActions, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(actions)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Orb.entries.forEach { orb ->
            KeyButton(orb.imageUrl, orb.key, orb.title, PaperCard, CircleShape, Modifier.weight(1f)) { current.onOrb(orb) }
        }
        KeyButton(INVOKE_IMAGE, "R", "Invoke", ShowGold, RoundedCornerShape(10.dp), Modifier.weight(1f)) { current.onInvoke() }
    }
}

@Composable
private fun KeyButton(image: String, key: String, label: String, color: Color, imageShape: Shape, modifier: Modifier, onPress: () -> Unit) {
    val press by rememberUpdatedState(onPress)
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .heightIn(min = 92.dp)
            .pressScale(pressed)
            .shadow(5.dp, shape)
            .clip(shape)
            .background(color)
            .border(3.dp, PaperEdge, shape)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true
                    press()
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        GamePicture(source = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(46.dp).clip(imageShape))
        Text(key, color = Ink, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}
