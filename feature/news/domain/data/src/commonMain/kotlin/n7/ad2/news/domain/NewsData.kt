package n7.ad2.news.domain

import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import n7.ad2.items.domain.model.News
import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase
import n7.ad2.news.domain.internal.GetArticleUseCaseImpl
import n7.ad2.news.domain.internal.GetNewsUseCaseImpl
import n7.ad2.news.domain.internal.NewsLoader
import n7.ad2.news.domain.internal.SteamPost

/**
 * Dota 2 news from the public Steam News API: it needs no key and no scraping.
 *
 * @param httpGet the text behind an address, it fails when there is none
 */
class NewsData(httpGet: suspend (url: String) -> String, private val io: CoroutineDispatcher, log: (text: String) -> Unit) {

    private val loader = NewsLoader(httpGet)

    /** What the last [loadPage] got, it has all the pages before it too: an article of the list is not asked for once more. */
    @Volatile private var loaded = emptyList<SteamPost>()

    /** Never fails: a page that could not be loaded is empty. */
    val getNews: GetNewsUseCase = GetNewsUseCaseImpl(loader, io, log)
    val getArticle: GetArticleUseCase = GetArticleUseCaseImpl(httpGet, io, loaded = { loaded })

    /** The same page for a list without a database: it fails, so the screen can tell about it. */
    suspend fun loadPage(page: Int): List<News> = withContext(io) {
        val posts = loader.posts(page)
        loaded = posts
        loader.page(posts, page)
    }
}
