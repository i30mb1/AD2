package n7.ad2.companion.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.CompanionState

/** Everything of "My match" as it looks in [state]. */
@Composable
internal fun CompanionScreen(state: CompanionState, actions: CompanionActions, catalog: Catalog) {
    if (state !is CompanionState.Live) BarIcons(isLight = false)
    Box(Modifier.fillMaxSize().background(Palette.base)) {
        when (state) {
            CompanionState.Intro -> IntroScreen(actions, catalog)
            is CompanionState.Allow -> AllowScreen(state.isBlocked, actions)
            CompanionState.Loading -> Unit
            CompanionState.NoNetwork -> NoNetworkScreen(actions)
            is CompanionState.Setup -> SetupScreen(state, actions)
            is CompanionState.Ready -> ReadyScreen(state.isDotaAround, actions)
            is CompanionState.Home -> HomeScreen(state, actions, catalog)
            is CompanionState.Live -> LiveScreen(state.live, state.reminders, state.lastMatch, actions, catalog)
            CompanionState.Lost -> LostScreen(actions)
        }
    }
}
