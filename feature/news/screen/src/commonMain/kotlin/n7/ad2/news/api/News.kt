package n7.ad2.news.api

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.LoadingScreen
import n7.ad2.items.domain.model.News
import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.news.internal.ArticleViewModel
import n7.ad2.news.internal.LoadedPosts
import n7.ad2.news.internal.NewsFeedViewModel
import n7.ad2.news.internal.compose.ArticleScreen
import n7.ad2.news.internal.compose.NewsScreen

/** The posts under the picked filter, wherever they are kept. */
@Stable
interface NewsPosts {
    val count: Int

    /** The list asks for a post when it is about to show it, so this is the time to load the next ones. Null until the post is here. */
    operator fun get(index: Int): NewsVO?
}

/**
 * The list of the news for the one who keeps the posts: Android has them in its database.
 *
 * @param openPart how much of the screen is open from under the menu, 1 is all of it
 */
@Composable
fun NewsList(posts: NewsPosts, filter: NewsFilter, onFilter: (filter: NewsFilter) -> Unit, onPost: (id: String) -> Unit, openPart: () -> Float = { 1f }) =
    NewsScreen(posts, filter, onFilter, onPost, openPart)

/**
 * The list of the news right from the internet, for the iPhone.
 *
 * @param openPart 0 leaves no room for the clock of the phone: there is something else above the list
 */
@Composable
fun NewsList(viewModel: NewsFeedViewModel, onPost: (id: String) -> Unit, openPart: () -> Float = { 1f }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose { }
    }
    val posts = remember(viewModel, state.posts) { LoadedPosts(state.posts, onEndNear = viewModel::loadMore) }
    Box {
        NewsList(posts, state.filter, viewModel::setFilter, onPost, openPart)
        if (state.posts.isEmpty()) {
            when {
                state.isLoading -> LoadingScreen()
                state.error != null -> ErrorScreen(state.error, onRetryClicked = viewModel::retry)
            }
        }
    }
}

/** One post as a page. */
@Composable
fun ArticlePage(viewModel: ArticleViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ArticleScreen(state, onBack = onBack, onRetry = viewModel::load)
}

/** @param loadPage fails when there is no internet, pages are counted from 1, an empty one is after the last */
fun newsFeedViewModel(loadPage: suspend (page: Int) -> List<News>) = NewsFeedViewModel(loadPage = loadPage)

/** @param getPost what the list knows about the post */
fun articleViewModel(getPost: suspend () -> News, getArticle: GetArticleUseCase) = ArticleViewModel(getPost, getArticle)
