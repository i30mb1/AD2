package n7.ad2.tournaments.internal.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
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
import kotlinx.coroutines.withContext
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.tournaments.internal.data.Dota2Ru
import n7.ad2.tournaments.internal.data.MatchStatus

internal class MatchViewModel @AssistedInject constructor(
    @Assisted private val url: String,
    private val dispatchers: DispatchersProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(url: String): MatchViewModel
    }

    sealed interface State {
        data object Loading : State
        data class Content(val details: MatchDetails) : State
        data class Error(val error: Throwable) : State
    }

    val state = MutableStateFlow<State>(State.Loading)

    init {
        load()
    }

    fun load() {
        flow { emit(read()) }
            .onStart { state.value = State.Loading }
            .onEach { details -> state.value = State.Content(details) }
            .catch { error -> state.value = State.Error(error) }
            .launchIn(viewModelScope)
    }

    /**
     * Runs while the screen is on: a match that is on or about to start is read again, and the page changes in place.
     * A failed read keeps what is shown and is tried again; ends when the match is over.
     */
    suspend fun keepFresh() {
        while (true) {
            val shown = state.filterIsInstance<State.Content>().first().details
            delay(refreshDelay(shown.status) ?: return)
            val fresh = try {
                read()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (ignored: Exception) {
                continue
            }
            if (state.value is State.Content) state.value = State.Content(fresh)
        }
    }

    private suspend fun read(): MatchDetails = withContext(dispatchers.IO) { MatchDetailsParser.parse(url, Dota2Ru.html(url)) }
}

/** How long the page of a match waits before it is read again, null when nothing on it changes any more. */
internal fun refreshDelay(status: MatchStatus): Duration? = when (status) {
    MatchStatus.LIVE -> 30.seconds
    MatchStatus.UPCOMING -> 60.seconds
    MatchStatus.FINISHED -> null
}
