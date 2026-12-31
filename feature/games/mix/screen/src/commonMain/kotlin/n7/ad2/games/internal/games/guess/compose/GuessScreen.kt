package n7.ad2.games.internal.games.guess.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.SearchField
import n7.ad2.games.internal.compose.Appear
import n7.ad2.games.internal.compose.Buzz
import n7.ad2.games.internal.compose.BuzzOnIncrease
import n7.ad2.games.internal.compose.DimColor
import n7.ad2.games.internal.compose.Fold
import n7.ad2.games.internal.compose.GamePicture
import n7.ad2.games.internal.compose.Unfold
import n7.ad2.games.internal.compose.isKeyboardOpen
import n7.ad2.games.internal.compose.isLarge
import n7.ad2.games.internal.compose.isLying
import n7.ad2.games.internal.compose.pressClickable
import n7.ad2.games.internal.compose.stageChange
import n7.ad2.games.internal.dayTitle
import n7.ad2.games.internal.games.guess.GuessMark
import n7.ad2.games.internal.games.guess.GuessPlan
import n7.ad2.games.internal.games.guess.GuessViewModel
import n7.ad2.games.internal.games.guess.suggestions
import n7.ad2.games.resources.*
import n7.ad2.heroes.domain.model.Hero
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class GuessActions(
    val onGuess: (name: String) -> Unit = {},
    val onTrain: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onExit: () -> Unit = {},
)

@Composable
internal fun GuessScreen(state: GuessViewModel.State, actions: GuessActions) {
    // the tries of today that come from the phone at the start are not felt
    if (state.hidden != null) BuzzOnIncrease(state.tries.size, if (state.isSolved) Buzz.GOOD else Buzz.BAD)
    AnimatedContent(
        targetState = state,
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.color.background)
            .systemBarsPadding()
            .imePadding()
            .padding(start = 16.dp, end = 16.dp, top = if (isLying && !isLarge) 6.dp else 12.dp),
        contentAlignment = Alignment.TopCenter,
        // every game has a field of its own, what is typed does not go to the next one
        contentKey = { Triple(it.hidden?.name, it.isTraining, it.isOver) },
        transitionSpec = { stageChange() },
        label = "guess",
    ) { shown ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when {
                shown.hidden == null -> Unit
                shown.isOver -> GuessEnd(shown, shown.hidden, actions)
                else -> GuessPlay(shown, actions.onGuess)
            }
        }
    }
}

/** The field on top and the latest try right under it: the keyboard covers neither of them */
@Composable
private fun GuessPlay(state: GuessViewModel.State, onGuess: (name: String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()
    val isTyping = isKeyboardOpen
    LaunchedEffect(state.tries.size, isTyping) { scroll.animateScrollTo(0) }
    val field: @Composable () -> Unit = {
        Column {
            // on a phone the keyboard leaves no place for the name of the game
            Appear(visible = !isTyping || isLarge, enter = Unfold, exit = Fold) { Header(state) }
            SearchField(query, onQueryChange = { query = it }, hint = stringResource(Res.string.guess_hint), modifier = Modifier.heightIn(min = 48.dp))
            Found(query, state) { hero ->
                query = ""
                onGuess(hero.name)
            }
        }
    }
    if (isLying) {
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(20.dp)) {
            Box(Modifier.weight(1f)) { field() }
            Tries(state, scroll, Modifier.weight(1.1f))
        }
    } else {
        Column(Modifier.widthIn(max = ReadableWidth), Arrangement.spacedBy(8.dp)) {
            field()
            Tries(state, scroll, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Header(state: GuessViewModel.State) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(stringResource(Res.string.guess), color = AppTheme.color.textColor, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
        val kind = if (state.isTraining) stringResource(Res.string.guess_training) else dayTitle(state.date).replace(' ', '\u00a0')
        Text("${stringResource(Res.string.guess_try, state.tries.size + 1, GuessPlan.TRIES)} · $kind", color = AppTheme.color.textSecondaryColor, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** The heroes with the typed letters in the name, one of them is tapped to be named */
@Composable
private fun Found(query: String, state: GuessViewModel.State, onPick: (hero: Hero) -> Unit) {
    val found = remember(query, state.heroes) { suggestions(query, state.heroes) { it.name } }
    val named = remember(state.tries) { state.tries.map { it.hero.name }.toSet() }
    val left = found.filter { it.name !in named }
    when {
        left.isNotEmpty() -> LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(left, key = { it.name }, contentType = { "hero" }) { hero -> FoundHero(hero) { onPick(hero) } }
        }
        query.isNotBlank() -> Text(
            text = stringResource(if (found.isEmpty()) Res.string.guess_nobody else Res.string.guess_named),
            color = AppTheme.color.textSecondaryColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun FoundHero(hero: Hero, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).pressClickable(onClick = onClick).clip(RoundedCornerShape(12.dp)).background(AppTheme.color.surface).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GamePicture(hero.avatarUrl, contentDescription = null, modifier = Modifier.size(72.dp, 48.dp), contentScale = ContentScale.Crop)
        Text(hero.name, color = AppTheme.color.textColor, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** The tries, the latest one first, and what the marks mean under them */
@Composable
private fun Tries(state: GuessViewModel.State, scroll: ScrollState, modifier: Modifier) {
    Column(modifier.verticalScroll(scroll).padding(bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
        TryRows(state)
        Text(
            text = stringResource(if (state.isTraining) Res.string.guess_rules_training else Res.string.guess_rules_day),
            color = AppTheme.color.textSecondaryColor,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        GuessMark.entries.forEach { mark ->
            Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                MarkCell(mark)
                Text(stringResource(mark.words), color = DimColor, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

/** The tries of a tablet that stands are not stretched over all of its width */
internal val ReadableWidth = 640.dp
