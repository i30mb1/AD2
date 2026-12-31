package n7.ad2.companion.internal.compose

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.Link
import n7.ad2.companion.engine.LiveState
import n7.ad2.companion.engine.Plate
import n7.ad2.companion.engine.Signal
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.PlayedMatch
import n7.ad2.companion.internal.Reminders
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.BackHandler
import org.jetbrains.compose.resources.stringResource

/** What the player opens over the match, the last one is on the screen. */
private enum class LivePage { SETTINGS, PICK, SEARCH }

@Composable
internal fun LiveScreen(live: LiveState, reminders: Reminders, lastMatch: PlayedMatch?, actions: CompanionActions, catalog: Catalog) {
    var pages by rememberSaveable { mutableStateOf(listOf<LivePage>()) }
    val touches = remember { Touches() }
    val isIdle = rememberIsIdle(touches, RETURN_AFTER)
    val match = live.match
    val isDead = match?.death != null
    var wasDead by rememberSaveable { mutableStateOf(isDead) }

    fun open(page: LivePage) {
        touches.add()
        pages = pages + page
    }

    fun pick(valve: String) {
        actions.onGoalPicked(valve)
        pages = emptyList()
    }
    // the player is in the game again: the phone goes back to the match by itself
    LaunchedEffect(isIdle) { if (isIdle) pages = emptyList() }
    LaunchedEffect(isDead) {
        if (wasDead && !isDead) pages = emptyList()
        wasDead = isDead
    }
    // the phone shakes and the words are on the main screen
    LaunchedEffect(live.signal?.id) { if (live.signal is Signal.NoTeleport) pages = emptyList() }
    BackHandler(enabled = pages.isNotEmpty()) { pages = pages.dropLast(1) }
    KeepScreenOn(true)
    val rune = live.signal as? Signal.Rune
    // the last one is still on the screen while it goes out
    val lastRune = remember { mutableStateOf(rune) }
    SideEffect { if (rune != null) lastRune.value = rune }
    BarIcons(isLight = rune != null && !isSystemInDarkTheme())

    // above the pages: the hero is there at once when the player comes back
    val figure = match?.hero?.let { heroFigure(it) }
    val shift = rememberShift()
    val lesson = remember(lastMatch, catalog) { lastMatch?.lesson(catalog) }
    Box(Modifier.fillMaxSize().countTouches(touches)) {
        val onBack = { pages = pages.dropLast(1) }
        when (pages.lastOrNull()) {
            LivePage.SETTINGS -> SettingsPage(reminders, actions, onBack)
            LivePage.PICK -> PickPage(
                goal = match?.plate as? Plate.Goal,
                options = match?.options.orEmpty(),
                against = match?.against.orEmpty(),
                respawn = match?.death?.seconds,
                owned = match?.owned.orEmpty(),
                catalog = catalog,
                onPick = { pick(it.valve) },
                onSearch = { open(LivePage.SEARCH) },
                onBack = onBack,
            )
            LivePage.SEARCH -> SearchPage(catalog.goals, onPick = { pick(it.valve) }, onTyped = touches::add, onBack = onBack)
            null -> if (match == null) {
                Box(Modifier.fillMaxSize().quiet())
            } else {
                LiveContent(
                    match = match,
                    figure = figure,
                    lesson = lesson,
                    actions = remember(actions) { LiveTaps({ open(LivePage.PICK) }, { actions.onGoalPicked(it.valve) }, { open(LivePage.SEARCH) }, { actions.onUltimateSeen(it.valve) }) },
                    isFaded = live.link == Link.FADING,
                    areKeysOn = reminders.areKeysOn,
                    isWithoutTeleport = live.signal is Signal.NoTeleport,
                    shift = shift,
                    header = { LiveHeader(match, onSettings = { open(LivePage.SETTINGS) }) },
                )
            }
        }
        Crossfade(rune?.id, animationSpec = tween(ALERT_FADE, easing = EaseOut), label = "alert") { id -> if (id != null) lastRune.value?.let { RuneAlert(it, match?.hero, match?.enemies.orEmpty()) } }
        SignalAttention(live.signal, if (reminders.isVoiceOn) rememberVoice(stringResource(Res.string.companion_voice_language)) else null)
    }
}

private const val RETURN_AFTER = 20_000L
private const val ALERT_FADE = 200
