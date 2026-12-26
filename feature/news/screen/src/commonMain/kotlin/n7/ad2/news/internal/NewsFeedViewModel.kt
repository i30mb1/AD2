package n7.ad2.news.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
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
class NewsFeedViewModel internal constructor(private val now: () -> Instant = Clock.System::now, private val loadPage: suspend (page: Int) -> List<News>) : ViewModel() {

    /** [error] is why the last page did not come. */
    internal data class State(val filter: NewsFilter = NewsFilter.ALL, val posts: List<NewsVO> = emptyList(), val isLoading: Boolean = true, val error: Throwable? = null)

    private val _state = MutableStateFlow(State())
    internal val state: StateFlow<State> = _state.asStateFlow()

    /** All that came, by their addresses: an open post is known even when the list has begun anew. */
    private val known = HashMap<String, News>()

    /** The same posts as they are shown: their dates are slow to write, so each is made once. */
    private val shown = HashMap<String, NewsVO>()

    // the addresses in the order of the list: a new post moves the others, so a page may begin with the end of the one before it
    private var listed = LinkedHashSet<String>()
    private var pages = 0
    private var isOver = false
    private var wanted = ENOUGH
    private var askedAt = now()
    private var loadJob: Job? = null
    private var refreshJob: Job? = null

    init {
        loadMore()
    }

    /** The post of the list, for its page. */
    fun post(id: String): News = known.getValue(id)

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

    /** The list is shown: the posts that have come since the last time go above the old ones, which stay until then. */
    internal fun refresh() {
        if (now() - askedAt < FRESH || loadJob?.isActive == true) return
        if (listed.isEmpty()) return retry()
        askedAt = now()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            try {
                val page = loadPage(1)
                if (page.isEmpty()) return@launch
                val fresh = LinkedHashSet(page.map { it.articleUrl })
                // so many new ones that some are between the page and the list: the pages are counted from the beginning again
                if (fresh.none { it in listed }) {
                    pages = 1
                    isOver = false
                } else {
                    fresh += listed
                }
                keep(page)
                listed = fresh
                // a list that has begun anew may have too few posts for the filter
                setFilter(_state.value.filter)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // the old list is better than none
            }
        }
    }

    internal fun loadMore() {
        if (loadJob?.isActive == true) return
        wanted = _state.value.posts.size + ENOUGH
        load()
    }

    /** A page has the posts of all the filters, so the picked one may need a few pages. */
    private fun load() {
        if (isOver || loadJob?.isActive == true) return
        refreshJob?.cancel()
        askedAt = now()
        loadJob = viewModelScope.launch {
            try {
                while (!isOver && _state.value.posts.size < wanted) {
                    val page = loadPage(pages + 1)
                    pages++
                    isOver = page.isEmpty()
                    keep(page)
                    page.forEach { listed += it.articleUrl }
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

    private fun keep(page: List<News>) = page.forEach { post ->
        known[post.articleUrl] = post
        shown[post.articleUrl] = post.toVO(id = post.articleUrl)
    }

    private fun postsOf(filter: NewsFilter): List<NewsVO> = listed.map(shown::getValue)
        .filter { post -> filter == NewsFilter.ALL || post.isOfficial == (filter == NewsFilter.OFFICIAL) }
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
private val FRESH = 1.minutes
