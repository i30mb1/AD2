package n7.ad2.tournaments.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.TournamentMatch
import n7.ad2.tournaments.internal.TournamentsScreen
import n7.ad2.tournaments.internal.TournamentsViewModel
import n7.ad2.tournaments.internal.match.MatchScreen
import n7.ad2.tournaments.internal.match.MatchViewModel

/**
 * The matches that are on, the schedule and the results.
 *
 * @param onMatch is given the address of the match, [matchViewModel] reads its page
 * @param openPart how much of the screen is open from under the menu, 1 is all of it
 */
@Composable
fun MatchesPage(viewModel: TournamentsViewModel, onMatch: (url: String) -> Unit, openPart: () -> Float = { 1f }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose { }
    }
    TournamentsScreen(state, onMatchClicked = { match -> onMatch(match.url) }, onRetryClicked = viewModel::load, openPart)
}

/**
 * One match, it is read again by itself while it is on the screen.
 *
 * @param onChannel opens a channel of Twitch, without it the channel is opened as a page of the internet
 */
@Composable
fun MatchPage(viewModel: MatchViewModel, onBack: () -> Unit, onChannel: ((channel: String) -> Unit)? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() } }
    MatchScreen(
        state = state,
        onBackClicked = onBack,
        onRetryClicked = viewModel::load,
        onWatchClicked = { details ->
            val channel = details.twitchChannel
            if (channel != null && onChannel != null) onChannel(channel) else details.broadcastPage()?.let(uriHandler::openSafely)
        },
    )
}

/** The address comes from the site and there may be no browser: a tap that does nothing is better than a closed app. */
private fun UriHandler.openSafely(url: String) = try {
    openUri(url)
} catch (_: IllegalArgumentException) {
}

private fun MatchDetails.broadcastPage(): String? = twitchChannel?.let { "https://www.twitch.tv/$it" } ?: streamUrl

fun tournamentsViewModel(loadMatches: suspend () -> List<TournamentMatch>) = TournamentsViewModel(loadMatches = loadMatches)

/** @param loadMatch reads the page of the match */
fun matchViewModel(loadMatch: suspend () -> MatchDetails) = MatchViewModel(loadMatch)
