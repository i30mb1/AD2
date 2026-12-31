package n7.ad2.itempage.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import n7.ad2.itempage.internal.domain.usecase.GetItemInfoUseCase
import n7.ad2.itempage.internal.domain.vo.VOItemPage

class ItemInfoViewModel internal constructor(
    private val getItemInfoUseCase: GetItemInfoUseCase,
    private val language: () -> String,
    private val itemName: String,
    changedIn: Flow<String?>,
) : ViewModel() {

    internal sealed interface State {
        data object Loading : State
        data class Content(val page: VOItemPage) : State
        data class Error(val error: Throwable) : State
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    internal val state: StateFlow<State> = _state.asStateFlow()

    /** Sound of the ability that is playing now, null when nothing plays. */
    private val _playingUrl = MutableStateFlow<String?>(null)
    internal val playingUrl: StateFlow<String?> = _playingUrl.asStateFlow()

    /** The newest patch when it has touched the item, null until it is known. */
    private val _changedIn = MutableStateFlow<String?>(null)
    internal val changedIn: StateFlow<String?> = _changedIn.asStateFlow()

    init {
        changedIn
            .onEach { version -> _changedIn.value = version }
            // the page is whole without it
            .catch { }
            .launchIn(viewModelScope)
        load()
    }

    internal fun load() {
        getItemInfoUseCase(itemName, language())
            .onStart { _state.value = State.Loading }
            .onEach { page -> _state.value = State.Content(page) }
            .catch { error -> _state.value = State.Error(error) }
            .launchIn(viewModelScope)
    }

    internal fun onStartPlaying(url: String) {
        _playingUrl.value = url
    }

    /** The sound is over or could not be played. */
    fun onEndPlaying() {
        _playingUrl.value = null
    }
}
