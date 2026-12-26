package n7.ad2.games.internal.games.show.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.games.internal.compose.AnswerLook
import n7.ad2.games.internal.compose.Appear
import n7.ad2.games.internal.compose.CircleLetter
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.Fold
import n7.ad2.games.internal.compose.GamePicture
import n7.ad2.games.internal.compose.LineColor
import n7.ad2.games.internal.compose.PopIn
import n7.ad2.games.internal.compose.ShowGold
import n7.ad2.games.internal.compose.Unfold
import n7.ad2.games.internal.compose.answerLook
import n7.ad2.games.internal.compose.isLarge
import n7.ad2.games.internal.compose.isLying
import n7.ad2.games.internal.compose.isTight
import n7.ad2.games.internal.compose.pressClickable
import n7.ad2.games.internal.games.show.BuildQuestion
import n7.ad2.games.internal.games.show.BuildTile
import n7.ad2.games.internal.games.show.ShowKind
import n7.ad2.games.internal.games.show.ShowOption
import n7.ad2.games.internal.games.show.ShowQuestion
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.games.show.Voice
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkBad
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.InkGood
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.internal.paper.PaperEdge
import n7.ad2.games.resources.*
import org.jetbrains.compose.resources.stringResource

/** Cards lie a little askew, like on a table */
private val tilts = listOf(-1.2f, 0.8f, 0.6f, -0.7f)

@Composable
internal fun ColumnScope.QuestionView(state: ShowViewModel.State, question: ShowQuestion, actions: ShowActions) {
    when (question) {
        is ShowQuestion.Pick -> {
            if (question.kind == ShowKind.VOICE) VoiceCard(state, question, actions) else SpellCard(question)
            val faceDown = state.match.current.final && state.buzzShare == null && state.myAnswer == null
            AnimatedContent(
                targetState = faceDown,
                modifier = Modifier.weight(1f, fill = false),
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = 0.92f)) togetherWith fadeOut(tween(120)) },
                label = "buzz",
            ) { down ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (down) BuzzBoard(state, actions) else Answers(state, question.options, actions)
                }
            }
        }
        is ShowQuestion.Compare -> CompareView(state, question, actions)
        is ShowQuestion.Build -> BuildView(state, question.question, actions)
    }
}

/** The spell to guess about: for the mana question with its level */
@Composable
private fun SpellCard(question: ShowQuestion.Pick) {
    // the pictures of the heroes take all the height an iPad has, the numbers leave a lot of it
    val picture = when {
        isTight -> 56.dp
        isLarge && question.options.none { it.imageUrl != null } -> 200.dp
        else -> 104.dp
    }
    PaperPanel {
        GamePicture(
            source = question.spellImage,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(picture).clip(RoundedCornerShape(14.dp)).border(3.dp, Ink.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
        )
        if (question.kind == ShowKind.MANA) {
            Text(stringResource(Res.string.show_level, question.spellLevel), color = InkDim, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** The voice: plays by itself when the question opens, one more time on a tap; without a sound - the line as text */
@Composable
private fun VoiceCard(state: ShowViewModel.State, question: ShowQuestion.Pick, actions: ShowActions) {
    PaperPanel {
        Crossfade(targetState = state.voice == Voice.PLAYING, label = "speaker") { playing -> Text(if (playing) "🔊" else "🔈", fontSize = if (isTight) 20.sp else 40.sp) }
        AnimatedContent(targetState = state.voice, transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) }, label = "voice") { voice ->
            when (voice) {
                Voice.PLAYING -> Text(stringResource(Res.string.show_voice_playing), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Voice.FAILED -> Text(
                    stringResource(Res.string.show_voice_failed, question.voice?.text.orEmpty()),
                    color = Ink,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                )
                Voice.READY -> {
                    val canReplay = state.replaysLeft > 0 && state.phase == ShowViewModel.State.Phase.QUESTION
                    Text(
                        stringResource(Res.string.show_voice_replay, state.replaysLeft),
                        color = if (canReplay) Ink else InkDim,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .pressClickable(enabled = canReplay, onClick = actions.onReplay)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.5.dp, if (canReplay) Ink else InkDim.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                Voice.LOADING, Voice.NONE -> Text(stringResource(Res.string.show_voice_loading), color = InkDim, fontSize = 14.sp)
            }
        }
        // after the answer everyone sees what the line was
        AnimatedVisibility(visible = state.myAnswer != null && state.voice != Voice.FAILED, enter = Unfold, exit = Fold, label = "line") {
            Text("«${question.voice?.text.orEmpty()}»", color = InkDim, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Four answer cards in two rows; where two rows leave no height for the pictures - in one */
@Composable
private fun Answers(state: ShowViewModel.State, options: List<ShowOption>, actions: ShowActions) {
    BoxWithConstraints {
        val nameHeight = nameHeight()
        val numberHeight = lineHeight(NumberSize, NumberLineShare)
        fun pictureHeight(columns: Int) = pictureHeight(maxWidth, maxHeight, columns, rows = options.size / columns, nameHeight * nameLines(columns))
        val isLow = if (options.any { it.imageUrl != null }) pictureHeight(2) < pictureHeight(options.size) else maxHeight < (numberHeight + NumberPadding * 2 + CardPadding * 2) * 2 + CardGap
        // the fuse unfolds under the question and takes some height; after the answer the voice card grows too, but the cards stay in their places
        val columns = remember { mutableIntStateOf(2) }
        if (isLow && state.myAnswer == null) columns.intValue = options.size
        val inRow = columns.intValue.coerceAtLeast(1)
        // the paper around a number gives way before the number itself
        val rows = (options.size / inRow).coerceAtLeast(1)
        val numberPadding = (((maxHeight - CardGap * (rows - 1)) / rows - numberHeight) / 2 - CardPadding).coerceIn(0.dp, if (isLarge) LargeNumberPadding else NumberPadding)
        Column(verticalArrangement = Arrangement.spacedBy(CardGap)) {
            options.chunked(inRow).forEachIndexed { row, cards ->
                Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) {
                    cards.forEachIndexed { column, option ->
                        val index = row * inRow + column
                        AnswerCard(option, index, state, pictureHeight(inRow), Modifier.weight(1f), nameLines(inRow), numberPadding) { actions.onPick(index) }
                    }
                }
            }
        }
    }
}

private val CardGap = 12.dp
private val CardPadding = 8.dp
private val NumberPadding = 18.dp
private val LargeNumberPadding = 56.dp
private val NameSize = 15.sp
private val NumberSize = 30.sp
private val ValueLine = 28.sp

/** Part of the size of the letters: a line of a fixed height grows on Android when the letters get smaller, and a text that has to fit shrinks to nothing */
private val NameLineShare = 1.3.em
private val NumberLineShare = 1.2.em

/** The cards of one row are narrow */
private fun nameLines(columns: Int): Int = if (columns > 2) 2 else 1

@Composable
private fun nameHeight(): Dp = lineHeight(NameSize, NameLineShare)

/** In whole pixels, as the text takes it */
@Composable
private fun lineHeight(size: TextUnit, share: TextUnit): Dp = with(LocalDensity.current) { ceil(size.toPx() * share.value).toDp() }

/** The height of the pictures on the cards: 16:10 where there is a place for it, lower where there is not */
private fun pictureHeight(width: Dp, height: Dp, columns: Int, rows: Int, nameHeight: Dp): Dp {
    val cardWidth = (width - CardGap * (columns - 1)) / columns
    val cardHeight = (height - CardGap * (rows - 1)) / rows
    return minOf((cardWidth - CardPadding * 2) / 1.6f, cardHeight - CardPadding * 3 - nameHeight).coerceAtLeast(0.dp)
}

@Composable
private fun AnswerCard(option: ShowOption, index: Int, state: ShowViewModel.State, pictureHeight: Dp, modifier: Modifier, nameLines: Int = 1, numberPadding: Dp = NumberPadding, onClick: () -> Unit) {
    val hidden = index in state.hidden
    val reveal = state.myAnswer != null
    val look = answerLook(isRight = option.isRight, isPicked = state.picked == index, reveal = reveal)
    val marked = look == AnswerLook.RIGHT || look == AnswerLook.WRONG
    val edge by animateColorAsState(
        when (look) {
            AnswerLook.RIGHT -> InkGood
            AnswerLook.WRONG -> InkBad
            AnswerLook.PICKED -> ShowGold
            AnswerLook.IDLE -> PaperEdge
        },
        label = "answer edge",
    )
    // after the answer the right card turns green and a wrong pick red with a thick edge, the rest step back
    val tint by animateColorAsState(
        when (look) {
            AnswerLook.RIGHT -> InkGood.copy(alpha = 0.25f)
            AnswerLook.WRONG -> InkBad.copy(alpha = 0.25f)
            else -> InkGood.copy(alpha = 0f)
        },
        label = "answer tint",
    )
    val edgeWidth by animateDpAsState(if (marked) 5.dp else 3.dp, label = "answer edge width")
    // 50 на 50 fades the wrong pair away
    val shown by animateFloatAsState(
        when {
            hidden -> 0.25f
            reveal && !marked -> 0.5f
            else -> 1f
        },
        label = "answer shown",
    )
    // the right answer springs up a little, a wrong pick shakes its head
    val lift by animateFloatAsState(if (look == AnswerLook.RIGHT) 1.04f else 1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow), label = "answer lift")
    val shake = remember { Animatable(0f) }
    LaunchedEffect(look) {
        if (look == AnswerLook.WRONG) listOf(12f, -10f, 8f, -6f, 3f, 0f).forEach { shake.animateTo(it, tween(45)) }
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .pressClickable(enabled = state.canAnswer && !hidden, onClick = onClick)
            .graphicsLayer {
                scaleX = lift
                scaleY = lift
                translationX = shake.value.dp.toPx()
            }
            .rotate(tilts[index % tilts.size])
            .alpha(shown),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(5.dp, shape)
                .clip(shape)
                .background(PaperCard)
                .background(tint)
                .border(edgeWidth, edge, shape)
                .padding(CardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(CardPadding),
        ) {
            if (option.imageUrl != null) {
                GamePicture(
                    source = option.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(pictureHeight).clip(RoundedCornerShape(10.dp)),
                )
                // the name is the answer: a long one is written smaller or, where all the cards stand in one row, in two lines
                Box(Modifier.heightIn(min = nameHeight() * nameLines), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = option.label,
                        style = LocalTextStyle.current.copy(color = Ink, lineHeight = NameLineShare, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center),
                        maxLines = if (' ' in option.label) nameLines else 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = FittingLetters(smallest = 5.sp, largest = NameSize),
                    )
                }
            } else {
                // a cut number is another number: in a narrow card it gets smaller
                BasicText(
                    text = option.label,
                    style = LocalTextStyle.current.copy(color = Ink, lineHeight = NumberLineShare, fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = FittingLetters(smallest = 12.sp, largest = NumberSize),
                    modifier = Modifier.padding(vertical = numberPadding),
                )
            }
        }
        Appear(visible = marked, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
            AnswerMark(right = look == AnswerLook.RIGHT)
        }
    }
}

/** ✓ on the right answer, ✗ on a wrong pick */
@Composable
private fun AnswerMark(right: Boolean) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(if (right) InkGood else InkBad).border(2.dp, PaperEdge, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CircleLetter(if (right) "✓" else "✕", Color.White, 16.sp, circle = 30.dp, FontWeight.ExtraBold)
    }
}

/** The final before the buzz: the answers lie face down */
@Composable
private fun BuzzBoard(state: ShowViewModel.State, actions: ShowActions) {
    BoxWithConstraints {
        val buttonHeight = with(LocalDensity.current) { BuzzLine.toDp() } + BuzzPadding * 2
        // on a low screen there is a place only for the button
        val hasCards = maxHeight >= FaceDownHeight + CardGap + buttonHeight
        Column(verticalArrangement = Arrangement.spacedBy(CardGap)) {
            if (hasCards) FaceDownCards()
            BuzzButton(state, actions)
        }
    }
}

private val FaceDownHeight = 64.dp
private val BuzzPadding = 22.dp
private val BuzzLine = 28.sp

@Composable
private fun FaceDownCards() {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) { index ->
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier.weight(1f).height(FaceDownHeight).rotate(tilts[index]).shadow(4.dp, shape).clip(shape).background(Ink).border(3.dp, PaperEdge, shape),
                contentAlignment = Alignment.Center,
            ) {
                Text("?", color = ShowGold, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun BuzzButton(state: ShowViewModel.State, actions: ShowActions) {
    val shape = RoundedCornerShape(18.dp)
    Text(
        text = stringResource(Res.string.show_buzz),
        color = Ink,
        fontSize = 26.sp,
        lineHeight = BuzzLine,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(enabled = state.phase == ShowViewModel.State.Phase.QUESTION, onClick = actions.onBuzz)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(ShowGold)
            .border(3.dp, PaperEdge, shape)
            .padding(vertical = BuzzPadding),
    )
}

/** Two heroes and a stat: tap the one who has more; the values open after the answer */
@Composable
private fun ColumnScope.CompareView(state: ShowViewModel.State, question: ShowQuestion.Compare, actions: ShowActions) {
    PaperPanel {
        Text(stringResource(question.stat.question), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    }
    BoxWithConstraints(Modifier.weight(1f, fill = false)) {
        val nameHeight = nameHeight()
        val valueHeight = with(LocalDensity.current) { ValueLine.toDp() }
        val pictureHeight = pictureHeight(maxWidth, maxHeight - valueHeight - CardPadding, columns = question.options.size, rows = 1, nameHeight)
        Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) {
            question.options.forEachIndexed { index, option ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(CardPadding)) {
                    AnswerCard(option, index, state, pictureHeight, Modifier.fillMaxWidth()) { actions.onPick(index) }
                    val value = if (state.myAnswer != null) question.values[index] else "?"
                    AnimatedContent(targetState = value, transitionSpec = { PopIn togetherWith fadeOut(tween(100)) }, label = "value") {
                        Text(it, color = Color.White, fontSize = 22.sp, lineHeight = ValueLine, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

/** The item and its slots, the tiles to pick from and the button */
@Composable
private fun ColumnScope.BuildView(state: ShowViewModel.State, build: BuildQuestion, actions: ShowActions) {
    val reveal = state.myAnswer != null
    // where the tiles have no height left, the item scrolls away with them
    val isTight = isTight
    if (!isTight) BuildItem(state, build)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isTight) BuildItem(state, build)
        build.tiles.chunked(4).forEachIndexed { row, tiles ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.forEachIndexed { column, tile ->
                    val index = row * 4 + column
                    BuildTileCard(tile, isSelected = index in state.tiles, reveal = reveal, enabled = state.canAnswer, modifier = Modifier.weight(1f)) { actions.onTile(index) }
                }
            }
        }
    }
    // on its side it stands with the helps, here the tiles take all the height
    if (!isLying) BuildButton(state, build, actions)
}

/** What to build with its price, and the slots for the parts */
@Composable
private fun BuildItem(state: ShowViewModel.State, build: BuildQuestion) {
    // lower slots let the first tiles look out from under them
    val slotHeight = if (isTight) 36.dp else 48.dp
    PaperPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GamePicture(
                source = build.target.imageUrl,
                contentDescription = build.target.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 72.dp, height = 52.dp).clip(RoundedCornerShape(10.dp)),
            )
            Column(Modifier.weight(1f)) {
                Text(build.target.title, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 2)
                Text(stringResource(Res.string.build_pick, build.slots), color = InkDim, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text(build.target.cost.toString(), color = Color(0xFF9A6B12), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val chosen = state.tiles.toList()
            repeat(build.slots) { slot ->
                val tile = chosen.getOrNull(slot)?.let { build.tiles[it] }
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier.weight(1f).height(slotHeight).clip(shape).background(Ink.copy(alpha = if (tile != null) 0.12f else 0.05f)).border(1.5.dp, InkDim.copy(alpha = 0.5f), shape),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(targetState = tile, transitionSpec = { PopIn togetherWith fadeOut(tween(100)) }, contentAlignment = Alignment.Center, label = "slot") { inSlot ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (inSlot != null) TileImage(inSlot) else Text("+", color = InkDim, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BuildButton(state: ShowViewModel.State, build: BuildQuestion, actions: ShowActions, modifier: Modifier = Modifier) {
    val ready = state.canAnswer && state.tiles.size == build.slots
    val shape = RoundedCornerShape(12.dp)
    // it stands beside the helps: until it can be pressed it looks like a help that is used up
    val paper by animateColorAsState(if (ready) ShowGold else Color.Transparent, label = "build")
    val edge by animateColorAsState(if (ready) ShowGold else LineColor, label = "build edge")
    val ink by animateColorAsState(if (ready) Ink else DimColor, label = "build ink")
    Text(
        text = stringResource(Res.string.build_button),
        color = ink,
        fontSize = 16.sp,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .pressClickable(enabled = ready, onClick = actions.onBuild)
            .clip(shape)
            .background(paper)
            .border(1.dp, edge, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    )
}

@Composable
private fun BuildTileCard(tile: BuildTile, isSelected: Boolean, reveal: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val edge by animateColorAsState(
        when {
            reveal && tile.isCorrect -> InkGood
            reveal && isSelected -> InkBad
            isSelected -> ShowGold
            else -> PaperEdge
        },
        label = "tile edge",
    )
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .pressClickable(enabled = enabled, onClick = onClick)
            .clip(shape)
            .background(PaperCard)
            .border(2.dp, edge, shape)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // a picked tile already lies in a slot, here it fades
        val contentAlpha by animateFloatAsState(if (isSelected && !reveal) 0.4f else 1f, label = "tile picked")
        Box(Modifier.size(48.dp, 36.dp).clip(RoundedCornerShape(6.dp)).alpha(contentAlpha), contentAlignment = Alignment.Center) { TileImage(tile) }
        Text(
            text = tile.item?.cost?.toString() ?: stringResource(Res.string.build_recipe),
            color = InkDim,
            fontSize = 11.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp).alpha(contentAlpha),
        )
    }
}

@Composable
private fun TileImage(tile: BuildTile) {
    val item = tile.item
    if (item == null) {
        Text("📜", fontSize = 20.sp)
    } else {
        GamePicture(
            source = item.imageUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)),
        )
    }
}
