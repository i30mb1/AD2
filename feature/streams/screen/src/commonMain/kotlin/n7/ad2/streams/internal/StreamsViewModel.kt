package n7.ad2.streams.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import n7.ad2.streams.internal.data.Streams
import n7.ad2.streams.internal.model.StreamsLanguage
import n7.ad2.streams.internal.model.VOStream
import n7.ad2.streams.internal.model.toVO

private const val FIRST_PAGE = 99
private const val NEXT_PAGE = 33
private val FRESH = 1.minutes

/** @param loadPage [NEXT_PAGE] streams or so in a language after the cursor of the page before */
class StreamsViewModel internal constructor(
    private val now: () -> Instant = Clock.System::now,
    private val loadPage: suspend (first: Int, after: String, language: String?) -> Streams,
) : ViewModel() {

    /** [error] is why the beginning of the list did not come. While another language is on its way the old streams stay. */
    internal data class State(val streams: List<VOStream> = emptyList(), val isLoading: Boolean = true, val isLoadingMore: Boolean = false, val error: Throwable? = null)

    private val _language = MutableStateFlow(StreamsLanguage.ALL)
    internal val language: StateFlow<StreamsLanguage> = _language.asStateFlow()

    private val _state = MutableStateFlow(State())
    internal val state: StateFlow<State> = _state.asStateFlow()

    /** There is something to look at. */
    val hasStreams: Flow<Boolean> = _state.map { it.streams.isNotEmpty() }

    /** Empty when there is nothing to load after the list. */
    private var cursor = ""
    private var pages = 0
    private var askedAt = now()
    private var loadJob: Job? = null
    private var refreshJob: Job? = null

    init {
        load()
    }

    internal fun setLanguage(language: StreamsLanguage) {
        if (language == _language.value) return
        _language.value = language
        load()
    }

    internal fun retry() = load()

    private fun load() {
        loadJob?.cancel()
        refreshJob?.cancel()
        askedAt = now()
        cursor = ""
        pages = 1
        _state.update { it.copy(isLoading = true, isLoadingMore = false, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val page = loadPage(FIRST_PAGE, "", _language.value.code)
                cursor = page.pagination.cursor
                _state.value = State(emptyList<VOStream>().with(page), isLoading = false)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(isLoading = false, error = error) }
            }
        }
    }

    /** The list is shown: the streams come and go, so in a minute its beginning is read again. The old one stays until then. */
    internal fun refresh() {
        if (now() - askedAt < FRESH) return
        if (_state.value.streams.isEmpty()) return load()
        askedAt = now()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            try {
                val page = loadPage(FIRST_PAGE, "", _language.value.code)
                // the pages after the first one go on from where they are
                if (pages == 1) cursor = page.pagination.cursor
                _state.update { it.copy(streams = (page.list.map { stream -> stream.toVO() } + it.streams.drop(FIRST_PAGE)).distinctBy { stream -> stream.streamerName }) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // the old list is better than none
            }
        }
    }

    /** The end of the list is near. */
    internal fun loadMore() {
        if (cursor.isEmpty() || loadJob?.isActive == true) return
        val after = cursor
        // if the page does not come the list ends here
        cursor = ""
        pages++
        _state.update { it.copy(isLoadingMore = true) }
        loadJob = viewModelScope.launch {
            try {
                val page = loadPage(NEXT_PAGE, after, _language.value.code)
                cursor = page.pagination.cursor
                _state.update { it.copy(streams = it.streams.with(page), isLoadingMore = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    /** The viewers come and go, so a stream may move to the next page and come again. */
    private fun List<VOStream>.with(page: Streams): List<VOStream> = (this + page.list.map { it.toVO() }).distinctBy { it.streamerName }
}
