package n7.ad2.companion.internal.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.Habits
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.Role
import n7.ad2.companion.engine.habits
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.PlayedMatch
import n7.ad2.companion.internal.ProfileState
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.BackHandler
import n7.ad2.core.ui.dateText
import n7.ad2.core.ui.daysSince
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Waiting for a game, with the matches played before. */
@Composable
internal fun HomeScreen(state: CompanionState.Home, actions: CompanionActions, catalog: Catalog) {
    var isInSettings by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var isInHabits by rememberSaveable { mutableStateOf(false) }
    var isInProfile by rememberSaveable { mutableStateOf(false) }
    var isInWards by rememberSaveable { mutableStateOf(false) }
    // by the Valve name of the hero, as the player has said
    var roles by rememberSaveable { mutableStateOf(mapOf<String, Role>()) }
    LaunchedEffect(state.justPlayed) {
        if (state.justPlayed != null) {
            opened = state.justPlayed
            actions.onJustPlayedShown()
        }
    }
    val match = state.matches.firstOrNull { it.summary.matchId == opened }
    LaunchedEffect(match?.summary?.matchId) { match?.let { actions.onMatchOpened(it.summary.matchId) } }
    val habits = remember(state.matches) { habits(state.matches.map { it.summary to it.story }) }
    val openHabits = habits?.takeIf { isInHabits }
    val touches = remember { Touches() }
    val isForgotten = rememberIsIdle(touches, WAIT_FOR_GAME)
    // with an old address nothing will come, so there is nothing to wait for; a network that is gone often comes back in a few seconds
    KeepScreenOn(touches.isWatching || !state.isAddressOld && (state.isDotaAround || !isForgotten))
    // the phone may wait here for hours, so the page asks as well
    LifecycleStartEffect(state.profile is ProfileState.Agreed, isInProfile) {
        if (state.profile is ProfileState.Agreed) actions.onProfileShown()
        onStopOrDispose { }
    }
    BackHandler(enabled = isInSettings || isInProfile || isInWards || openHabits != null || match != null) {
        when {
            match != null -> opened = null
            isInProfile -> isInProfile = false
            isInSettings -> isInSettings = false
            isInWards -> isInWards = false
            else -> isInHabits = false
        }
    }

    Box(Modifier.fillMaxSize().countTouches(touches)) {
        when {
            match != null -> MatchPage(
                match = match,
                replay = state.replay?.takeIf { it.matchId == match.summary.matchId }?.replay,
                isBeingRead = match.summary.matchId in state.untold,
                role = roles[match.summary.heroValve],
                catalog = catalog,
                onRole = { roles += match.summary.heroValve to it },
                onWatching = { touches.isWatching = it },
                onBack = { opened = null },
            )
            isInProfile -> ProfilePage(state.profile, actions, catalog) { isInProfile = false }
            isInSettings -> SettingsPage(
                reminders = state.reminders,
                actions = actions,
                onBack = { isInSettings = false },
                isProfileOn = state.profile is ProfileState.Agreed,
                onProfile = { isOn -> if (isOn) isInProfile = true else actions.onProfileForgotten() },
            )
            isInWards -> WardsPage { isInWards = false }
            openHabits != null -> HabitsPage(openHabits) { isInHabits = false }
            else -> Matches(state, habits, actions, catalog, onSettings = { isInSettings = true }, onProfile = { isInProfile = true }, onHabits = { isInHabits = true }, onWards = { isInWards = true }, onOpen = { opened = it })
        }
        val isDark = rememberIsIdle(touches, if (match != null || isInProfile || isInWards || openHabits != null) DARK_AFTER_READING else DARK_AFTER) && !state.isAddressOld
        AnimatedVisibility(isDark, enter = fadeIn(tween(FADE, easing = EaseOut)), exit = fadeOut(tween(FADE, easing = EaseOut))) { DarkWaiting(touches::add) }
    }
}

@Composable
private fun Matches(state: CompanionState.Home, habits: Habits?, actions: CompanionActions, catalog: Catalog, onSettings: () -> Unit, onProfile: () -> Unit, onHabits: () -> Unit, onWards: () -> Unit, onOpen: (String) -> Unit) {
    Page(header = { PageHeader(stringResource(Res.string.companion_title), actions::onBack) { SettingsButton(onSettings) } }) { bottom ->
        if (state.matches.isEmpty()) {
            NoMatches(state, actions, onProfile, onWards, bottom)
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = bottom)) {
                item { Waiting(state, actions) }
                item { ProfileRow(state.profile, onProfile, Modifier.padding(bottom = 12.dp).wider()) }
                if (habits != null) item { HabitRow(habits, onHabits, Modifier.padding(bottom = 12.dp).wider()) }
                item { WardsRow(onWards, Modifier.padding(bottom = 24.dp).wider()) }
                item { Heading(stringResource(Res.string.companion_home_matches), 24, Modifier.padding(top = 8.dp, bottom = 12.dp)) }
                items(state.matches, key = { it.summary.matchId }) { match ->
                    HairLine()
                    MatchRow(match, catalog) { onOpen(match.summary.matchId) }
                }
            }
        }
    }
}

@Composable
private fun Waiting(state: CompanionState.Home, actions: CompanionActions, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 22.dp, bottom = 20.dp), Arrangement.spacedBy(24.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            val (color, text) = when {
                state.isOffline -> Palette.red to Res.string.companion_home_offline
                state.isAddressOld -> Palette.gold to Res.string.companion_home_moved
                else -> Palette.green to Res.string.companion_home_waiting
            }
            Box(Modifier.size(20.dp).background(color.copy(alpha = .16f), CircleShape).padding(5.dp).background(color, CircleShape))
            Body(stringResource(text), 18, weight = FontWeight.Medium)
        }
        when {
            state.isOffline -> if (actions.hasNetworkSettings) WideButton(stringResource(Res.string.companion_network_button), actions::onOpenNetworkSettings, icon = Res.drawable.companion_ic_wifi)
            state.isAddressOld -> WideButton(stringResource(Res.string.companion_home_update), actions::onConnect, icon = Res.drawable.companion_ic_download)
        }
    }
}

@Composable
private fun ColumnScope.NoMatches(state: CompanionState.Home, actions: CompanionActions, onProfile: () -> Unit, onWards: () -> Unit, bottom: Dp) {
    BoxWithConstraints(Modifier.weight(1f)) {
        val isLow = maxHeight < 440.dp
        var waiting by remember { mutableIntStateOf(0) }
        if (!isLow) {
            Spacer(
                Modifier.matchParentSize()
                    // the head stays under a button or a second line
                    .offset { IntOffset(0, (waiting - ONE_LINE.roundToPx()).coerceAtLeast(0)) }
                    // the hero is wider than the page of a tablet
                    .requiredWidth(windowSize.width)
                    .emptyArt(),
            )
        }
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 24.dp)) {
            Column(Modifier.onSizeChanged { waiting = it.height }) {
                Waiting(state, actions)
                ProfileRow(state.profile, onProfile, Modifier.padding(bottom = 12.dp).wider())
                WardsRow(onWards, Modifier.padding(bottom = 24.dp).wider())
            }
            Spacer(Modifier.weight(1f))
            // with an old address or without a network starting Dota is not enough
            if (!state.isAddressOld && !state.isOffline) {
                Heading(stringResource(Res.string.companion_home_empty), 36, Modifier.padding(bottom = 12.dp))
                Body(stringResource(Res.string.companion_home_empty_text), 18, color = Palette.dim)
            }
            Spacer(Modifier.height(bottom + if (isLow) 0.dp else 36.dp))
        }
    }
}

/** A hero that is only guessed in the dark, so that an empty page is not just a page with a text. */
@Composable
private fun Modifier.emptyArt(light: Float = .28f): Modifier {
    val painter = painterResource(Res.drawable.companion_art_juggernaut)
    return graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        alpha = light
    }.drawWithCache {
        val side = 760.dp.toPx() * (size.height / 728.dp.toPx()).coerceIn(.6f, 1.2f)
        val mask = Brush.verticalGradient(.06f to Color.Transparent, .24f to Color.Black, .46f to Color.Black, .7f to Color.Transparent)
        onDrawBehind {
            translate(size.width / 2 - side * .6f, side * .05f) { with(painter) { draw(Size(side, side)) } }
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }
}

@Composable
private fun MatchRow(match: PlayedMatch, catalog: Catalog, onOpen: () -> Unit) {
    val summary = match.summary
    val hero = catalog.hero(summary.heroValve)
    Row(Modifier.tap(rowShape, stringResource(Res.string.companion_match_open), onOpen).heightIn(min = 70.dp).padding(vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        HeroAndScore(match, hero, nameSize = 18, scoreSize = 28, Modifier.weight(1f))
        Glyph(Res.drawable.companion_ic_next, 22.dp, color = Palette.dim)
    }
}

/** @param hero null when the app does not know it yet */
internal fun PlayedMatch.heroName(hero: Hero?): String = hero?.name ?: summary.heroValve.removePrefix("npc_dota_hero_")

@Composable
internal fun HeroAndScore(match: PlayedMatch, hero: Hero?, nameSize: Int, scoreSize: Int, modifier: Modifier = Modifier) {
    val summary = match.summary
    HeroLine(match.heroName(hero), "${summary.kills}/${summary.deaths}/${summary.assists}", hero, nameSize, scoreSize, modifier) { ResultAndDay(summary.isWin, playedDay(match.playedAt)) }
}

/**
 * The score goes under the name when a word of the name would be torn beside it.
 *
 * @param about what else is known of the match, a line under the name
 */
@Composable
internal fun HeroLine(name: String, score: String, hero: Hero?, nameSize: Int, scoreSize: Int, modifier: Modifier = Modifier, about: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val room = maxWidth - PICTURE - GAP * 2 - numberWidth(score, scoreSize)
        val isBelow = name.split(' ').maxOf { bodyWidth(it, nameSize) } > room
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(GAP), Alignment.CenterVertically) {
            HeroPicture(hero)
            Column(Modifier.weight(1f)) {
                Body(name, nameSize, weight = FontWeight.SemiBold, maxLines = 2)
                about()
                if (isBelow) Number(score, scoreSize, Modifier.padding(top = 4.dp))
            }
            if (!isBelow) Number(score, scoreSize)
        }
    }
}

@Composable
internal fun ResultAndDay(isWin: Boolean?, day: String) {
    val result = when (isWin) {
        true -> stringResource(Res.string.companion_win)
        false -> stringResource(Res.string.companion_loss)
        null -> null
    }
    val text = buildAnnotatedString {
        if (result != null) {
            withStyle(SpanStyle(color = if (isWin == true) Palette.green else Palette.ink)) { append(result) }
            append(", $day")
        } else {
            append(day.replaceFirstChar(Char::uppercaseChar))
        }
    }
    Body(text, 16, color = Palette.dim)
}

@Composable
internal fun playedDay(playedAt: Long): String {
    return when (daysSince(playedAt)) {
        0 -> stringResource(Res.string.companion_today)
        1 -> stringResource(Res.string.companion_yesterday)
        else -> dateText(playedAt)
    }
}

/** Nothing happens for a minute: the lights go down, only the fire behind the hero breathes. A touch or a match brings the page back. */
@Composable
private fun DarkWaiting(onTouch: () -> Unit) {
    val shift = rememberShift()
    val fire = rememberInfiniteTransition(label = "fire")
    val breath by fire.animateFloat(.35f, 1f, infiniteRepeatable(tween(BREATH, easing = EaseInOut), RepeatMode.Reverse), label = "breath")
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).clickable(null, indication = null, onClick = onTouch)) {
        Spacer(Modifier.fillMaxSize().graphicsLayer { alpha = breath }.fireGlow())
        Sparks(Mood.EMBER.sparks)
        if (maxHeight >= 440.dp) Spacer(Modifier.fillMaxSize().offset(shift.x, shift.y).emptyArt(.5f))
        Column(Modifier.align(Alignment.BottomStart).windowInsetsPadding(screenInsets).padding(start = 24.dp, end = 24.dp, bottom = 36.dp).offset(shift.x, shift.y)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).graphicsLayer { alpha = breath }.background(Palette.green, CircleShape))
                Heading(stringResource(Res.string.companion_home_dark), 36)
            }
            Body(stringResource(Res.string.companion_home_dark_text), 18, Modifier.padding(top = 8.dp), Palette.dim.copy(alpha = .75f))
        }
    }
}

private fun Modifier.fireGlow(): Modifier = drawWithCache {
    val center = Offset(size.width * .6f, size.height * .3f)
    val brush = Brush.radialGradient(0f to Color(0xFF6B2C16), .5f to Color(0xFF2A120B), 1f to Color.Transparent, center = center, radius = 420.dp.toPx())
    onDrawBehind { drawRect(brush) }
}

/** Dota says nothing until its first game is loaded, so silence is also the search and the draft. The screen is almost black by then. */
private const val WAIT_FOR_GAME = 45 * 60_000L
private const val DARK_AFTER = 60_000L
private const val DARK_AFTER_READING = 180_000L
private const val FADE = 700
private val PICTURE = 72.dp
private val GAP = 14.dp
private const val BREATH = 4_500

/** The height of the words about the wait when nothing is under them. */
private val ONE_LINE = 66.dp
