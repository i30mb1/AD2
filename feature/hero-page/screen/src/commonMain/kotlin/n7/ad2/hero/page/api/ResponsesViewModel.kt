package n7.ad2.hero.page.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import n7.ad2.hero.page.internal.responses.ResponseGroup
import n7.ad2.hero.page.internal.responses.toResponseGroups

/**
 * The lines of a hero and the ones that are being saved.
 *
 * @param language of the app, "ru" or "en": the lines exist in both, the player may want to hear the other ones
 * @param readAsset the text of a file that comes with the app
 */
class ResponsesViewModel(
    private val heroName: String,
    language: String,
    private val readAsset: (path: String) -> String,
    private val hasAsset: (path: String) -> Boolean,
    private val files: ResponseFiles,
    private val io: CoroutineDispatcher,
) : ViewModel() {

    internal sealed interface State {
        data object Loading : State
        class Data(val groups: List<ResponseGroup>) : State
        class Error(val error: Throwable) : State
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    internal val state: StateFlow<State> = _state.asStateFlow()

    private val _language = MutableStateFlow(language)
    internal val language: StateFlow<String> = _language.asStateFlow()

    /** Names of the files. */
    private val _saving = MutableStateFlow(emptySet<String>())
    internal val saving: StateFlow<Set<String>> = _saving.asStateFlow()

    private val _errors = Channel<Throwable>(Channel.BUFFERED)
    internal val errors: Flow<Throwable> = _errors.receiveAsFlow()

    private var loading: Job? = null

    internal fun load(language: String = _language.value): Job {
        _language.value = language
        loading?.cancel()
        return viewModelScope.launch {
            _state.value = try {
                State.Data(withContext(io) { read(language) })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                State.Error(error)
            }
        }.also { loading = it }
    }

    /** The wiki of a language may have no lines of a hero (Kez and Largo in English), then the list is empty. */
    private fun read(language: String): List<ResponseGroup> {
        val path = "heroes/${heroName.lowercase().replace(' ', '_')}/$language/responses.json"
        return if (hasAsset(path)) readAsset(path).toResponseGroups(heroName, files.saved(heroName)) else emptyList()
    }

    /** @param onSaved gets the path of the file, at once when it is already there */
    internal fun save(response: HeroResponse, onSaved: (path: String) -> Unit = {}) {
        if (response.isSaved) return onSaved(response.address)
        if (response.fileName in _saving.value) return
        _saving.update { it + response.fileName }
        viewModelScope.launch {
            try {
                val path = files.save(response)
                load().join()
                path?.let(onSaved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _errors.send(error)
            } finally {
                _saving.update { it - response.fileName }
            }
        }
    }
}
