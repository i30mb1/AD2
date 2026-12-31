package n7.ad2.games.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.compose.GamesScreen
import n7.ad2.games.internal.dayTitle
import n7.ad2.games.internal.games.guess.GuessViewModel
import n7.ad2.games.internal.games.guess.compose.GuessActions
import n7.ad2.games.internal.games.guess.compose.GuessScreen
import n7.ad2.games.internal.games.invoker.InvokerViewModel
import n7.ad2.games.internal.games.invoker.compose.InvokerActions
import n7.ad2.games.internal.games.invoker.compose.InvokerScreen
import n7.ad2.games.internal.games.mid.MidViewModel
import n7.ad2.games.internal.games.mid.compose.MidActions
import n7.ad2.games.internal.games.mid.compose.MidScreen
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.games.show.compose.ShowActions
import n7.ad2.games.internal.games.show.compose.ShowScreen
import n7.ad2.games.internal.games.xo.XoViewModel
import n7.ad2.games.internal.games.xo.compose.XoActions
import n7.ad2.games.internal.games.xo.compose.XoScreen
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.stringResource

/**
 * The list of the games and the room with the others. Only it is seen by the players nearby, a game is not.
 *
 * @param openPart how much of the screen is out from under the menu, 0..1; it is read in the layout, not when the screen is built
 * @param onGame a game to open, its id is one of [GameIds]: picked here, started by the room or played again
 */
@Composable
fun Games(viewModel: GamesViewModel, openPart: () -> Float, onGame: (gameId: String, mode: GameMode) -> Unit, onDaily: () -> Unit) {
    LifecycleStartEffect(viewModel) {
        viewModel.setVisible(true)
        onStopOrDispose { viewModel.setVisible(false) }
    }
    WhileStarted(viewModel.openGame) { game -> onGame(game.gameId, game.mode) }
    // a game picked in the list is a solo one: over the network the host picks it in the room
    GamesScreen(viewModel, openPart, onGameClicked = { game -> onGame(game.id, GameMode.SOLO) }, onDailyClicked = onDaily)
}

/** @param onExit back to the list of the games */
@Composable
fun Xo(viewModel: XoViewModel, onExit: () -> Unit) {
    WhileStarted(viewModel.exit) { onExit() }
    XoScreen(
        state = viewModel.state.collectAsState().value,
        actions = remember(viewModel) {
            XoActions(
                onMove = viewModel::play,
                onOfferDraw = viewModel::offerDraw,
                onAcceptDraw = viewModel::acceptDraw,
                onDeclineDraw = viewModel::declineDraw,
                onResign = viewModel::resign,
                onAgain = viewModel::again,
                onOtherGame = viewModel::otherGame,
            )
        },
    )
}

/** @param onExit back to the list of the games */
@Composable
fun Invoker(viewModel: InvokerViewModel, onExit: () -> Unit) {
    WhileStarted(viewModel.exit) { onExit() }
    InvokerScreen(
        state = viewModel.state.collectAsState().value,
        elapsedMs = viewModel::elapsedMs,
        countdown = viewModel::countdown,
        actions = remember(viewModel) {
            InvokerActions(
                onOrb = viewModel::press,
                onInvoke = viewModel::invoke,
                onHint = viewModel::hint,
                onAgain = viewModel::again,
                onOtherGame = viewModel::otherGame,
            )
        },
    )
}

/** @param onExit back to the list of the games */
@Composable
fun Mid(viewModel: MidViewModel, onExit: () -> Unit) {
    WhileStarted(viewModel.exit) { onExit() }
    MidScreen(
        state = viewModel.state.collectAsState().value,
        sim = viewModel.sim,
        elapsedMs = viewModel::elapsedMs,
        countdown = viewModel::countdown,
        actions = remember(viewModel) {
            MidActions(
                onPickHero = viewModel::pickHero,
                onPickLevel = viewModel::pickLevel,
                onPickTraining = viewModel::pickTraining,
                onReady = viewModel::ready,
                onCreepTap = viewModel::onCreepTap,
                onHeroTap = viewModel::onHeroTap,
                onAgain = viewModel::again,
                onOtherGame = viewModel::otherGame,
            )
        },
    )
}

/**
 * «Кто этот герой?»: the hero of the day and the training after it.
 *
 * @param onExit back to the list of the games
 * @param onShare the result of the day goes to any chat as text with squares
 */
@Composable
fun Guess(viewModel: GuessViewModel, onExit: () -> Unit, onShare: (text: String) -> Unit) {
    val state = viewModel.state.collectAsState().value
    val shareTitle = stringResource(Res.string.guess_share_title, dayTitle(state.date))
    val share by rememberUpdatedState({ onShare(viewModel.shareText(shareTitle)) })
    val exit by rememberUpdatedState(onExit)
    GuessScreen(
        state = state,
        actions = remember(viewModel) { GuessActions(onGuess = viewModel::guess, onTrain = viewModel::train, onShare = { share() }, onExit = { exit() }) },
    )
}

/**
 * The quiz show and the challenge of the day.
 *
 * @param onExit back to the list of the games
 * @param onShare the result of the day goes to any chat as text with squares
 * @param online there is a play over the network, the players nearby share their results of the day
 */
@Composable
fun Show(viewModel: ShowViewModel, onExit: () -> Unit, onShare: (text: String) -> Unit, online: Boolean) {
    WhileStarted(viewModel.exit) { onExit() }
    val state = viewModel.state.collectAsState().value
    val shareTitle = stringResource(Res.string.daily_share_title, dayTitle(state.date))
    val share by rememberUpdatedState({ onShare(viewModel.shareText(shareTitle)) })
    ShowScreen(
        state = state,
        actions = remember(viewModel) {
            ShowActions(
                onBet = viewModel::toggleBet,
                onPick = viewModel::pick,
                onTile = viewModel::toggleTile,
                onBuild = viewModel::build,
                onBuzz = viewModel::buzz,
                onFifty = viewModel::fiftyFifty,
                onFreeze = viewModel::freeze,
                onReplay = viewModel::replayVoice,
                onAgain = viewModel::again,
                onOtherGame = viewModel::otherGame,
                onShare = { share() },
            )
        },
        online = online,
    )
}

/** Another screen is opened only from the one the player sees */
@Composable
private fun <T> WhileStarted(events: Flow<T>, onEvent: (T) -> Unit) {
    val current by rememberUpdatedState(onEvent)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(events, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { events.collect { current(it) } } }
}
