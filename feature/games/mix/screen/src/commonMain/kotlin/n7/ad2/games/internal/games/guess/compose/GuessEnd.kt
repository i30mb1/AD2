package n7.ad2.games.internal.games.guess.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.BigNumber
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.EndActions
import n7.ad2.games.internal.compose.EndRecord
import n7.ad2.games.internal.compose.GamePicture
import n7.ad2.games.internal.compose.GoldButton
import n7.ad2.games.internal.compose.LineButton
import n7.ad2.games.internal.compose.XpLine
import n7.ad2.games.internal.compose.isLying
import n7.ad2.games.internal.compose.points
import n7.ad2.games.internal.compose.windowHeight
import n7.ad2.games.internal.dayTitle
import n7.ad2.games.internal.games.guess.GuessHero
import n7.ad2.games.internal.games.guess.GuessPlan
import n7.ad2.games.internal.games.guess.GuessViewModel
import n7.ad2.games.internal.games.show.compose.PaperPanel
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The hidden hero, how many tries it took and, for the day, what it gave; then all the tries */
@Composable
internal fun GuessEnd(state: GuessViewModel.State, hidden: GuessHero, actions: GuessActions) {
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { keyboard?.hide() }
    val scroll = rememberScrollState()
    // over a low screen or with large letters the buttons would cover the most of it
    val isLow = windowHeight < RoomyHeight * LocalDensity.current.fontScale
    val page: @Composable (Modifier, @Composable ColumnScope.() -> Unit) -> Unit = { modifier, content ->
        Column(modifier) {
            Column(Modifier.weight(1f).verticalScroll(scroll), Arrangement.spacedBy(12.dp)) {
                content()
                if (isLow) Buttons(state, actions, Modifier.padding(bottom = 12.dp))
            }
            if (!isLow) Buttons(state, actions, Modifier.padding(vertical = 12.dp))
        }
    }
    if (isLying) {
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp), Arrangement.spacedBy(12.dp)) { Outcome(state, hidden) }
            page(Modifier.weight(1.1f)) { Gains(state) }
        }
    } else {
        page(Modifier.widthIn(max = ReadableWidth)) {
            Outcome(state, hidden)
            Gains(state)
        }
    }
}

@Composable
private fun Outcome(state: GuessViewModel.State, hidden: GuessHero) {
    Column {
        Text(stringResource(if (state.isSolved) Res.string.guess_end_solved else Res.string.guess_end_missed), color = AppTheme.color.textColor, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
        Text(if (state.isTraining) stringResource(Res.string.guess_training) else dayTitle(state.date), color = DimColor, fontSize = 14.sp)
    }
    PaperPanel {
        GamePicture(
            source = hidden.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(HERO_ART).clip(RoundedCornerShape(12.dp)),
        )
        Text(hidden.name, color = Ink, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        if (state.isSolved) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                BigNumber("${state.tries.size}", stringResource(Res.string.daily_of, GuessPlan.TRIES))
                if (!state.isTraining) {
                    val points = GuessPlan.points(state.tries.size, state.isSolved)
                    BigNumber(points(points), pluralStringResource(Res.plurals.daily_points, points))
                }
            }
        }
    }
}

/** What the day gave: the streak, the experience and the record; under them the tries */
@Composable
private fun Gains(state: GuessViewModel.State) {
    if (!state.isTraining) {
        Column {
            Text(pluralStringResource(Res.plurals.guess_streak, state.streak, state.streak), color = AppTheme.color.textColor, fontSize = 14.sp, lineHeight = 20.sp)
            XpLine(state.xp)
        }
        EndRecord(state.record, GameMode.SOLO)
    }
    TryRows(state)
}

/** The day is shared, then the training goes on as long as one likes */
@Composable
private fun Buttons(state: GuessViewModel.State, actions: GuessActions, modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val share = stringResource(Res.string.daily_share)
    val train = stringResource(Res.string.guess_training)
    val toGames = stringResource(Res.string.daily_to_games)
    val room = maxWidth / LocalDensity.current.fontScale
    when {
        state.isTraining -> EndActions(others = emptyList(), onAgain = actions.onTrain, onOtherGame = actions.onExit)
        room >= ThreeButtons -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton(share, actions.onShare, Modifier.weight(1f))
            LineButton(train, actions.onTrain, Modifier.weight(1f))
            LineButton(toGames, actions.onExit, Modifier.weight(1f))
        }
        room >= TwoButtons -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton(share, actions.onShare, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineButton(train, actions.onTrain, Modifier.weight(1f))
                LineButton(toGames, actions.onExit, Modifier.weight(1f))
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton(share, actions.onShare, Modifier.fillMaxWidth())
            LineButton(train, actions.onTrain, Modifier.fillMaxWidth())
            LineButton(toGames, actions.onExit, Modifier.fillMaxWidth())
        }
    }
}

private const val HERO_ART = 256f / 144f
private val RoomyHeight = 520.dp
private val ThreeButtons = 420.dp
private val TwoButtons = 280.dp
