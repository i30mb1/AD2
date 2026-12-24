package n7.ad2.news.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import n7.ad2.items.domain.model.News
import n7.ad2.news.api.NewsFilter
import n7.ad2.news.api.NewsPosts
import n7.ad2.news.api.NewsVO
import n7.ad2.news.api.toVO

/** The news that are kept in the memory only, page after page as the list goes down. */
class NewsFeedViewModel internal constructor(private val loadPage: suspend (page: Int) -> List<News>) : ViewModel() {

    /** [error] is why the last page did not come. */
    internal data class State(val filter: NewsFilter = NewsFilter.ALL, val posts: List<NewsVO> = emptyList(), val isLoading: Boolean = true, val error: Throwable? = null)

    private val _state = MutableStateFlow(State())
    internal val state: StateFlow<State> = _state.asStateFlow()

    // by their addresses: a new post moves the others, so a page may begin with the end of the one before it
    private val loaded = LinkedHashMap<String, News>()
    private var pages = 0
    private var isOver = false
    private var wanted = ENOUGH
    private var loadJob: Job? = null

    init {
        loadMore()
    }

    /** The post of the list, for its page. */
    fun post(id: String): News = loaded.getValue(id)

    internal fun setFilter(filter: NewsFilter) {
        val posts = postsOf(filter)
        wanted = ENOUGH
        val isEnough = isOver || posts.size >= wanted
        _state.update { it.copy(filter = filter, posts = posts, isLoading = !isEnough, error = null) }
        if (!isEnough) load()
    }

    internal fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        load()
    }

    internal fun loadMore() {
        if (loadJob?.isActive == true) return
        wanted = _state.value.posts.size + ENOUGH
        load()
    }

    /** A page has the posts of all the filters, so the picked one may need a few pages. */
    private fun load() {
        if (isOver || loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            try {
                while (!isOver && _state.value.posts.size < wanted) {
                    val page = loadPage(pages + 1)
                    pages++
                    isOver = page.isEmpty()
                    page.forEach { post -> loaded.getOrPut(post.articleUrl) { post } }
                    _state.update { it.copy(posts = postsOf(it.filter)) }
                }
                _state.update { it.copy(isLoading = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(isLoading = false, error = error) }
            }
        }
    }

    private fun postsOf(filter: NewsFilter): List<NewsVO> = loaded.values
        .filter { post -> filter == NewsFilter.ALL || post.isOfficial == (filter == NewsFilter.OFFICIAL) }
        .map { post -> post.toVO(id = post.articleUrl) }
}

internal class LoadedPosts(private val posts: List<NewsVO>, private val onEndNear: () -> Unit) : NewsPosts {
    override val count = posts.size

    override fun get(index: Int): NewsVO {
        if (index >= posts.size - END) onEndNear()
        return posts[index]
    }
}

private const val ENOUGH = 10
private const val END = 5
