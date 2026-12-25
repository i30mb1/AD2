package n7.ad2.tournaments.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import n7.ad2.tournaments.domain.TournamentsData
import n7.ad2.tournaments.domain.model.TournamentMatch

class TournamentsViewModel internal constructor(private val loadMatches: suspend () -> List<TournamentMatch>) : ViewModel() {

    internal sealed interface State {
        data object Loading : State
        data class Content(val matches: List<TournamentMatch>) : State
        data class Error(val error: Throwable) : State
    }

    internal val state = MutableStateFlow<State>(State.Loading)

    init {
        load()
    }

    internal fun load() {
        flow {
            val matches = loadMatches()
            if (matches.isEmpty()) error("no matches on ${TournamentsData.MATCHES_URL}")
            emit(matches)
        }
            .onStart { state.value = State.Loading }
            .onEach { matches -> state.value = State.Content(matches) }
            .catch { error -> state.value = State.Error(error) }
            .launchIn(viewModelScope)
    }
}
