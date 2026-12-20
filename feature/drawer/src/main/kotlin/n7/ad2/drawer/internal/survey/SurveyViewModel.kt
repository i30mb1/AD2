package n7.ad2.drawer.internal.survey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.drawer.internal.data.remote.model.VOMenuType
import n7.ad2.drawer.internal.domain.usecase.GetMenuItemsUseCase

/** @property sections what can be voted for, empty while it is being read */
internal data class SurveyState(val sections: List<Section> = emptyList(), val isClosed: Boolean = false) {

    data class Section(val type: VOMenuType, val title: String, val vote: Vote?)
}

internal class SurveyViewModel @AssistedInject constructor(
    private val getMenuItems: GetMenuItemsUseCase,
    private val survey: Survey,
    private val dispatchers: DispatchersProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(): SurveyViewModel
    }

    internal companion object {
        /** Somebody may change their mind at once. */
        val BEFORE_SENDING = 3.seconds
    }

    private val mutableState = MutableStateFlow(SurveyState())
    val state: StateFlow<SurveyState> = mutableState

    private var sending: Job? = null

    init {
        viewModelScope.launch {
            val menu = getMenuItems().single().filter { it.isEnable && it.type.answer != null }
            val votes = withContext(dispatchers.IO) { survey.votes }
            mutableState.update { state ->
                state.copy(sections = menu.map { SurveyState.Section(it.type, it.title, votes[it.type.answer]) }, isClosed = survey.isClosed)
            }
        }
        viewModelScope.launch(dispatchers.IO) {
            survey.check()
            mutableState.update { it.copy(isClosed = survey.isClosed) }
        }
    }

    fun onVote(type: VOMenuType, vote: Vote, text: String = "") {
        val section = type.answer ?: return
        mutableState.update { state -> state.copy(sections = state.sections.map { if (it.type == type) it.copy(vote = vote) else it }) }
        survey.vote(section, vote, text)
        sendLater()
    }

    fun onIdea(text: String) {
        survey.suggest(text)
        sendLater()
    }

    /** Who leaves the page earlier sends from the menu. */
    private fun sendLater() {
        sending?.cancel()
        sending = viewModelScope.launch {
            delay(BEFORE_SENDING)
            withContext(dispatchers.IO) { survey.send() }
            mutableState.update { it.copy(isClosed = survey.isClosed) }
        }
    }

    /** The name of the section in the form, in one language for everybody. */
    private val VOMenuType.answer: String?
        get() = when (this) {
            VOMenuType.COMPANION -> "Мой матч"
            VOMenuType.HEROES -> "Герои"
            VOMenuType.ITEMS -> "Предметы"
            VOMenuType.NEWS -> "Новости"
            VOMenuType.TOURNAMENTS -> "Турниры"
            VOMenuType.STREAMS -> "Стримы"
            VOMenuType.GAMES -> "Игры"
            VOMenuType.UNKNOWN -> null
        }
}
