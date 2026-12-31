package n7.ad2.companion.internal.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.ProfileState
import n7.ad2.companion.internal.data.Profile
import n7.ad2.companion.internal.data.ProfileHero
import n7.ad2.companion.internal.data.ProfileMatch
import n7.ad2.companion.internal.data.accountNumber
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.goldText
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The medal and the last matches of the player, before the agreement - what can be seen here. */
@Composable
internal fun ProfileRow(state: ProfileState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val (title, text) = when (state) {
        is ProfileState.Asked -> stringResource(Res.string.companion_profile_title) to stringResource(Res.string.companion_profile_offer)
        is ProfileState.Agreed -> {
            val profile = state.profile
            when {
                profile == null -> stringResource(Res.string.companion_profile_title) to stringResource(state.problem?.text ?: Res.string.companion_profile_loading)
                profile.games == 0 -> stringResource(Res.string.companion_profile_title) to stringResource(Res.string.companion_profile_hidden)
                else -> rankText(profile) to winsText(profile)
            }
        }
    }
    PlateRow(title, text, stringResource(Res.string.companion_profile_open), onOpen, modifier)
}

/** The own statistics from OpenDota; nothing is sent there before the player has read what it is and agreed. */
@Composable
internal fun ProfilePage(state: ProfileState, actions: CompanionActions, catalog: Catalog, onBack: () -> Unit) {
    Page(header = { PageHeader(stringResource(Res.string.companion_profile_title), onBack) }) { bottom ->
        when (state) {
            is ProfileState.Asked -> Question(state.number, actions, onBack)
            is ProfileState.Agreed -> when {
                state.profile == null -> Trouble(state, actions, bottom)
                state.profile.games == 0 -> Hidden(state, actions, bottom)
                else -> Statistics(state, state.profile, actions, catalog, PaddingValues(start = 24.dp, end = 24.dp, bottom = bottom))
            }
        }
    }
}

// ---- before the agreement

/** @param known the number of the account, null - Dota has not said it yet */
@Composable
private fun Question(known: String?, actions: CompanionActions, onLater: () -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    var isWrong by rememberSaveable { mutableStateOf(false) }
    val agree = {
        val number = known ?: accountNumber(typed)
        if (number != null) actions.onProfileAgreed(number) else isWrong = true
    }
    // the page ends above the keyboard, so the field is scrolled out from under it
    Column(Modifier.imePadding().verticalScroll(rememberScrollState()).windowInsetsPadding(screenInsets.only(WindowInsetsSides.Bottom)).padding(horizontal = 24.dp)) {
        Heading(stringResource(Res.string.companion_profile_question), 30, Modifier.padding(top = 22.dp, bottom = 8.dp))
        Body(stringResource(Res.string.companion_profile_about), 17, color = Palette.dim)
        val what = if (known != null) stringResource(Res.string.companion_profile_what_number, known) else stringResource(Res.string.companion_profile_what_text)
        Answer(Res.string.companion_profile_what, what)
        if (known == null) {
            NumberField(
                text = typed,
                onChange = {
                    typed = it.filter(Char::isDigit)
                    isWrong = false
                },
                onDone = agree,
                modifier = Modifier.padding(top = 12.dp),
            )
            Body(stringResource(if (isWrong) Res.string.companion_profile_id_wrong else Res.string.companion_profile_id_hint), 15, Modifier.padding(top = 8.dp), if (isWrong) Palette.pink else Palette.dim)
        }
        Answer(Res.string.companion_profile_whom, stringResource(Res.string.companion_profile_whom_text))
        Answer(Res.string.companion_profile_why, stringResource(Res.string.companion_profile_why_text))
        Body(stringResource(Res.string.companion_profile_undo), 15, Modifier.padding(top = 18.dp, bottom = 22.dp), Palette.dim)
        WideButton(stringResource(Res.string.companion_profile_agree), agree)
        WideButton(stringResource(Res.string.companion_profile_later), onLater, Modifier.padding(top = 12.dp), isMain = false)
    }
}

@Composable
private fun Answer(question: StringResource, answer: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(top = 18.dp)) {
        Body(stringResource(question), 15, color = Palette.gold, weight = FontWeight.Medium)
        Body(answer, 17)
    }
}

@Composable
private fun NumberField(text: String, onChange: (String) -> Unit, onDone: () -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxWidth().heightIn(min = 56.dp).border(1.dp, Palette.outline, CircleShape).padding(horizontal = 20.dp), Alignment.CenterStart) {
        val name = stringResource(Res.string.companion_profile_id)
        BasicTextField(
            value = text,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = name },
            singleLine = true,
            textStyle = TextStyle(fontSize = 18.sp, color = Palette.ink),
            cursorBrush = SolidColor(Palette.gold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) Body(name, 18, color = Palette.dim, maxLines = 1)
                    field()
                }
            },
        )
    }
}

// ---- after it

/** Nothing has been loaded yet. */
@Composable
private fun Trouble(state: ProfileState.Agreed, actions: CompanionActions, bottom: Dp) = Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = bottom)) {
    Heading(stringResource(state.problem?.text ?: Res.string.companion_profile_loading), 26, Modifier.padding(top = 22.dp, bottom = 8.dp))
    when (state.problem) {
        null -> Unit
        ProfileState.Problem.NO_INTERNET -> WideButton(stringResource(Res.string.companion_profile_again), actions::onProfileShown, Modifier.padding(top = 12.dp))
        ProfileState.Problem.BUSY, ProfileState.Problem.SILENT -> Body(stringResource(Res.string.companion_profile_wait), 17, color = Palette.dim)
    }
}

/** OpenDota does not know a single match of the player, or the player. */
@Composable
private fun Hidden(state: ProfileState.Agreed, actions: CompanionActions, bottom: Dp) = Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = bottom)) {
    Heading(stringResource(Res.string.companion_profile_hidden), 26, Modifier.padding(top = 22.dp, bottom = 8.dp))
    Body(stringResource(Res.string.companion_profile_hidden_text), 17, color = Palette.dim)
    if (state.isTyped) Body(stringResource(Res.string.companion_profile_hidden_typed), 17, Modifier.padding(top = 8.dp), Palette.dim)
    Source(state, actions)
}

@Composable
private fun Statistics(state: ProfileState.Agreed, profile: Profile, actions: CompanionActions, catalog: Catalog, padding: PaddingValues) {
    LazyColumn(contentPadding = padding) {
        item(contentType = "text") { Summary(state, profile, actions) }
        item(contentType = "title") { Title(Res.string.companion_profile_heroes) }
        items(profile.heroes, key = { "hero ${it.id}" }, contentType = { "hero" }) { HeroRow(it, catalog.hero(it.id)) }
        if (profile.matches.isNotEmpty()) {
            item(contentType = "title") { Title(Res.string.companion_home_matches) }
            items(profile.matches, key = { "match ${it.id}" }, contentType = { "match" }) { MatchRow(it, catalog.hero(it.hero)) }
        }
        item(contentType = "text") { Source(state, actions) }
    }
}

@Composable
private fun Summary(state: ProfileState.Agreed, profile: Profile, actions: CompanionActions) = Column(Modifier.padding(top = 22.dp)) {
    Heading(rankText(profile), 36)
    Body(gamesText(profile.games, profile.wins), 18, Modifier.padding(top = 4.dp), weight = FontWeight.Medium)
    Body(stringResource(Res.string.companion_profile_modes), 16, color = Palette.dim)
    if (state.problem != null) {
        Body(stringResource(state.problem.text), 16, Modifier.padding(top = 14.dp), Palette.pink)
        Body(stringResource(Res.string.companion_profile_old), 16, color = Palette.dim)
        if (state.problem == ProfileState.Problem.NO_INTERNET) {
            WideButton(stringResource(Res.string.companion_profile_again), actions::onProfileShown, Modifier.padding(top = 12.dp), isMain = false)
        }
    }
}

@Composable
private fun HeroRow(hero: ProfileHero, known: Hero?) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        HeroPicture(known)
        Column(Modifier.weight(1f)) {
            Body(heroName(known), 18, weight = FontWeight.SemiBold)
            Body(gamesText(hero.games, hero.wins), 16, color = Palette.dim)
        }
    }
}

@Composable
private fun MatchRow(match: ProfileMatch, hero: Hero?) {
    val minutes = stringResource(Res.string.companion_profile_minutes, (match.seconds / 60f).roundToInt())
    HeroLine(heroName(hero), "${match.kills}/${match.deaths}/${match.assists}", hero, nameSize = 18, scoreSize = 26, Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 8.dp)) {
        ResultAndDay(match.isWin, "${playedDay(match.startedAt)}, $minutes")
    }
}

/** Whose numbers they are. One that was typed may be typed wrong. */
@Composable
private fun Source(state: ProfileState.Agreed, actions: CompanionActions) {
    Body(stringResource(Res.string.companion_profile_source, state.number), 15, Modifier.padding(top = 24.dp), Palette.dim)
    if (state.isTyped) WideButton(stringResource(Res.string.companion_profile_id_change), actions::onProfileForgotten, Modifier.padding(top = 16.dp), isMain = false)
    Spacer(Modifier.height(12.dp))
}

// ---- words

@Composable
private fun heroName(hero: Hero?) = hero?.name ?: stringResource(Res.string.companion_profile_new_hero)

/** "Rank: Legend 3"; the last medal has no stars, but it may have a place. */
@Composable
private fun rankText(profile: Profile): String {
    val medal = profile.rank?.let { medals.getOrNull(it / 10 - 1) } ?: return stringResource(Res.string.companion_rank_none)
    val stars = profile.rank % 10
    val rank = when {
        profile.place != null -> stringResource(Res.string.companion_rank_place, stringResource(medal), profile.place)
        stars > 0 -> "${stringResource(medal)}\u00a0$stars"
        else -> stringResource(medal)
    }
    return stringResource(Res.string.companion_rank, rank)
}

@Composable
private fun winsText(profile: Profile): String {
    if (profile.matches.size < ENOUGH_FOR_WINS) return stringResource(Res.string.companion_profile_few)
    val wins = profile.matches.count(ProfileMatch::isWin)
    return pluralStringResource(Res.plurals.companion_profile_wins, wins, wins, profile.matches.size)
}

/** One win of one match is not a hundred per cent of anything. */
@Composable
private fun gamesText(games: Int, wins: Int): String {
    val rate = if (games < ENOUGH_FOR_RATE) {
        stringResource(Res.string.companion_profile_rate_few)
    } else {
        stringResource(Res.string.companion_profile_rate, "${(wins * 100f / games).roundToInt()}%")
    }
    return "${pluralStringResource(Res.plurals.companion_profile_games, games, goldText(games))}\u00a0· $rate"
}

private val medals = listOf(
    Res.string.companion_rank_herald,
    Res.string.companion_rank_guardian,
    Res.string.companion_rank_crusader,
    Res.string.companion_rank_archon,
    Res.string.companion_rank_legend,
    Res.string.companion_rank_ancient,
    Res.string.companion_rank_divine,
    Res.string.companion_rank_immortal,
)

private val ProfileState.Problem.text: StringResource
    get() = when (this) {
        ProfileState.Problem.NO_INTERNET -> Res.string.companion_profile_offline
        ProfileState.Problem.BUSY -> Res.string.companion_profile_busy
        ProfileState.Problem.SILENT -> Res.string.companion_profile_silent
    }

private const val ENOUGH_FOR_WINS = 5
private const val ENOUGH_FOR_RATE = 10
