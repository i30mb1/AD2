package n7.ad2.tournaments.internal.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus

/** @param loadMatch reads the page of the match */
class MatchViewModel internal constructor(private val loadMatch: suspend () -> MatchDetails) : ViewModel() {

    internal sealed interface State {
        data object Loading : State
        data class Content(val details: MatchDetails) : State
        data class Error(val error: Throwable) : State
    }

    internal val state = MutableStateFlow<State>(State.Loading)

    init {
        load()
    }

    internal fun load() {
        flow { emit(loadMatch()) }
            .onStart { state.value = State.Loading }
            .onEach { details -> state.value = State.Content(details) }
            .catch { error -> state.value = State.Error(error) }
            .launchIn(viewModelScope)
    }

    /**
     * Runs while the screen is on: a match that is on or about to start is read again, and the page changes in place.
     * A failed read keeps what is shown and is tried again; ends when the match is over.
     */
    internal suspend fun keepFresh() {
        while (true) {
            val shown = state.filterIsInstance<State.Content>().first().details
            delay(refreshDelay(shown.status) ?: return)
            val fresh = try {
                loadMatch()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (ignored: Exception) {
                continue
            }
            if (state.value is State.Content) state.value = State.Content(fresh)
        }
    }
}

/** How long the page of a match waits before it is read again, null when nothing on it changes any more. */
internal fun refreshDelay(status: MatchStatus): Duration? = when (status) {
    MatchStatus.LIVE -> 30.seconds
    MatchStatus.UPCOMING -> 60.seconds
    MatchStatus.FINISHED -> null
}
