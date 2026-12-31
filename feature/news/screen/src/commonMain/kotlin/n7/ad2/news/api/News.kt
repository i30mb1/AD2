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
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase
import n7.ad2.news.internal.ArticleViewModel
import n7.ad2.news.internal.LatestPatchViewModel
import n7.ad2.news.internal.LoadedPosts
import n7.ad2.news.internal.NewsFeedViewModel
import n7.ad2.news.internal.PatchCard
import n7.ad2.news.internal.PatchViewModel
import n7.ad2.news.internal.compose.ArticleScreen
import n7.ad2.news.internal.compose.NewsScreen
import n7.ad2.news.internal.compose.PatchScreen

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
 * @param patch what the card over the posts tells about, there is no card until a patch is known
 * @param openPart how much of the screen is open from under the menu, 1 is all of it
 */
@Composable
fun NewsList(
    posts: NewsPosts,
    filter: NewsFilter,
    onFilter: (filter: NewsFilter) -> Unit,
    onPost: (id: String) -> Unit,
    patch: LatestPatchViewModel,
    onPatch: (version: String) -> Unit,
    openPart: () -> Float = { 1f },
) = NewsScreen(posts, filter, onFilter, onPost, openPart, patch.newestCard(), onPatch)

/**
 * The list of the news right from the internet, for the iPhone.
 *
 * @param patch what the card over the posts tells about. It is kept on the phone, so it may be there without the posts
 * @param openPart how much of the screen is open from under the menu, 1 is all of it
 */
@Composable
fun NewsList(viewModel: NewsFeedViewModel, onPost: (id: String) -> Unit, patch: LatestPatchViewModel, onPatch: (version: String) -> Unit, openPart: () -> Float = { 1f }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose { }
    }
    val error = state.error.takeIf { state.posts.isEmpty() }
    val posts = remember(viewModel, state.posts) { LoadedPosts(state.posts, onEndNear = viewModel::loadMore) }
    Box {
        NewsScreen(
            posts = posts,
            filter = state.filter,
            onFilter = viewModel::setFilter,
            onPost = onPost,
            openPart = openPart,
            patch = patch.newestCard(),
            onPatch = onPatch,
            error = error?.let { { ErrorScreen(it, onRetryClicked = viewModel::retry) } },
        )
        if (state.isLoading && state.posts.isEmpty()) LoadingScreen()
    }
}

@Composable
private fun LatestPatchViewModel.newestCard(): PatchCard? {
    val card by card.collectAsStateWithLifecycle()
    LifecycleStartEffect(this) {
        refresh()
        onStopOrDispose { }
    }
    return card
}

/** One post as a page. */
@Composable
fun ArticlePage(viewModel: ArticleViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ArticleScreen(state, onBack = onBack, onRetry = viewModel::load)
}

/** What has changed in a patch. A hero and an item open their pages by the names the app knows them by. */
@Composable
fun PatchPage(viewModel: PatchViewModel, onBack: () -> Unit, onHero: (name: String) -> Unit, onItem: (key: String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PatchScreen(
        state = state,
        onBack = onBack,
        onVersion = viewModel::open,
        onSection = viewModel::setSection,
        onRetry = viewModel::retry,
        onTarget = { target ->
            when (target) {
                is PatchTarget.Hero -> onHero(target.name)
                is PatchTarget.Item -> onItem(target.key)
            }
        },
    )
}

/** @param loadPage fails when there is no internet, pages are counted from 1, an empty one is after the last */
fun newsFeedViewModel(loadPage: suspend (page: Int) -> List<News>) = NewsFeedViewModel(loadPage = loadPage)

/** @param getPost what the list knows about the post */
fun articleViewModel(getPost: suspend () -> News, getArticle: GetArticleUseCase) = ArticleViewModel(getPost, getArticle)

fun latestPatchViewModel(getLatestPatch: GetLatestPatchUseCase) = LatestPatchViewModel(getLatestPatch)

/** @param target the hero or the item the page opens at, null is the top */
fun patchViewModel(version: String, target: PatchTarget?, getPatches: GetPatchesUseCase, getPatch: GetPatchUseCase) = PatchViewModel(version, target, getPatches, getPatch)
