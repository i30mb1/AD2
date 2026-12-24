package n7.ad2.news.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import n7.ad2.items.domain.model.ArticleBlock
import n7.ad2.items.domain.model.News
import n7.ad2.items.domain.usecase.GetArticleUseCase

class ArticleViewModel internal constructor(private val getPost: suspend () -> News, private val getArticleUseCase: GetArticleUseCase) : ViewModel() {

    /** What the header shows, the list has it already, so it appears before the body is loaded. */
    internal data class Header(val title: String, val imageUrl: String, val source: String, val date: String, val author: String, val isOfficial: Boolean, val url: String)

    internal data class State(val header: Header?, val blocks: List<ArticleBlock>, val isLoading: Boolean, val isError: Boolean)

    private val _state = MutableStateFlow(State(header = null, blocks = emptyList(), isLoading = true, isError = false))
    internal val state: StateFlow<State> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    internal fun load() {
        loadJob?.cancel()
        _state.update { it.copy(isLoading = true, isError = false) }
        loadJob = flow {
            val post = getPost()
            _state.update { it.copy(header = post.toHeader()) }
            emitAll(getArticleUseCase(post.articleUrl))
        }
            .onEach { article -> _state.update { it.copy(blocks = article.blocks, isLoading = false) } }
            .catch { _state.update { it.copy(isLoading = false, isError = true) } }
            .launchIn(viewModelScope)
    }

    private fun News.toHeader() = Header(title, urlImage, source, formatLongNewsDate(date), author, isOfficial, articleUrl)
}
