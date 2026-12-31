package n7.ad2.news.ui.internal.screen.news

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import n7.ad2.android.DependenciesMap
import n7.ad2.android.DrawerPercentListener
import n7.ad2.android.HasDependencies
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.android.rememberDrawerPercent
import n7.ad2.core.ui.content
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel
import n7.ad2.news.api.NewsList
import n7.ad2.news.api.NewsPosts
import n7.ad2.news.api.NewsVO
import n7.ad2.news.api.latestPatchViewModel
import n7.ad2.news.internal.LatestPatchViewModel
import n7.ad2.news.ui.api.NewsDependencies
import n7.ad2.news.ui.internal.screen.article.ArticleFragment
import n7.ad2.news.ui.internal.screen.patch.PatchFragment

internal class NewsFragment @JvmOverloads constructor(override var dependenciesMap: DependenciesMap = emptyMap()) :
    Fragment(),
    HasDependencies {

    private val dependencies: NewsDependencies by lazyUnsafe { findDependencies() }
    private val viewModel: NewsViewModel by viewModel {
        val database = dependencies.appDatabase
        NewsViewModel(database, NewsRemoteMediator(database, dependencies.preference, dependencies.logger, dependencies.getNewsUseCase))
    }

    private val patchViewModel: LatestPatchViewModel by viewModel { latestPatchViewModel(dependencies.getLatestPatchUseCase) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val filter by viewModel.filter.collectAsStateWithLifecycle()
        val news = viewModel.news.collectAsLazyPagingItems()
        val openPart = rememberDrawerPercent(parentFragment as? DrawerPercentListener)
        NewsList(
            posts = remember(news) { PagedPosts(news) },
            filter = filter,
            onFilter = viewModel::setFilter,
            onPost = ::onNewsClicked,
            patch = patchViewModel,
            onPatch = { version -> open(PatchFragment.getInstance(version)) },
            openPart = { openPart.value },
        )
    }

    private fun onNewsClicked(id: String) = open(ArticleFragment.getInstance(newsID = id.toInt()))

    private fun open(page: Fragment) {
        getMainFragmentNavigator?.setMainFragment(page) {
            addToBackStack(null)
        }
    }
}

/** The pages of the database: asking for a post loads the pages around it. */
private class PagedPosts(private val news: LazyPagingItems<NewsVO>) : NewsPosts {
    override val count get() = news.itemCount

    override fun get(index: Int): NewsVO? = news[index]
}
