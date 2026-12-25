package n7.ad2.tournaments.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import n7.ad2.tournaments.domain.TournamentsData
import n7.ad2.tournaments.domain.model.TournamentMatch

class TournamentsViewModel internal constructor(private val now: () -> Instant = Clock.System::now, private val loadMatches: suspend () -> List<TournamentMatch>) : ViewModel() {

    internal sealed interface State {
        data object Loading : State

        /** @param today when the matches were read */
        data class Content(val matches: List<TournamentMatch>, val today: LocalDate) : State
        data class Error(val error: Throwable) : State
    }

    internal val state = MutableStateFlow<State>(State.Loading)
    private var askedAt = now()
    private var job: Job? = null

    init {
        load()
    }

    internal fun load() = read(isQuiet = false)

    /** The list is shown: what is on it goes out of date in a minute. The old matches stay until the new ones are here. */
    internal fun refresh() {
        if (now() - askedAt >= FRESH) read(isQuiet = state.value is State.Content)
    }

    private fun read(isQuiet: Boolean) {
        job?.cancel()
        askedAt = now()
        if (!isQuiet) state.value = State.Loading
        job = viewModelScope.launch {
            try {
                val matches = loadMatches()
                if (matches.isEmpty()) error("no matches on ${TournamentsData.MATCHES_URL}")
                state.value = State.Content(matches, now().toLocalDateTime(TimeZone.currentSystemDefault()).date)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (!isQuiet) state.value = State.Error(error)
            }
        }
    }
}

private val FRESH = 1.minutes
