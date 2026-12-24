package n7.ad2.news.domain.internal

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import n7.ad2.items.domain.model.Article
import n7.ad2.items.domain.usecase.GetArticleUseCase

/**
 * The feed (see [NewsLoader]) comes from the Steam News API, so the article body comes from the same API:
 * the pages of the sites are protected from scraping.
 */
internal class GetArticleUseCaseImpl(
    private val httpGet: suspend (url: String) -> String,
    private val io: CoroutineDispatcher,
    private val loaded: () -> List<SteamPost>,
) : GetArticleUseCase {

    override operator fun invoke(url: String): Flow<Article> = flow {
        val post = loaded().firstOrNull { it.url == url }
            ?: parseSteamPosts(httpGet("$STEAM_NEWS_URL&count=$NEWEST_POSTS&maxlength=0")).firstOrNull { it.url == url }
            ?: error("article $url is not in the feed anymore")
        emit(Article(ArticleHtmlParser.parse(post.html())))
    }.flowOn(io)

    private companion object {
        const val NEWEST_POSTS = 300
    }
}
