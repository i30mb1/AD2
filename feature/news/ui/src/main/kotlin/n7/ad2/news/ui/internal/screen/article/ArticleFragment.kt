package n7.ad2.news.ui.internal.screen.article

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import n7.ad2.android.findDependencies
import n7.ad2.core.ui.content
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel
import n7.ad2.news.api.ArticlePage
import n7.ad2.news.api.articleViewModel
import n7.ad2.news.internal.ArticleViewModel
import n7.ad2.news.ui.api.NewsDependencies
import n7.ad2.news.ui.internal.screen.news.toNews

internal class ArticleFragment : Fragment() {

    companion object {
        private const val NEWS_ID = "NEWS_ID"
        fun getInstance(newsID: Int) = ArticleFragment().apply {
            arguments = bundleOf(
                NEWS_ID to newsID,
            )
        }
    }

    private val newsID by lazyUnsafe { requireArguments().getInt(NEWS_ID) }
    private val dependencies: NewsDependencies by lazyUnsafe { findDependencies() }
    private val viewModel: ArticleViewModel by viewModel {
        val newsDao = dependencies.appDatabase.newsDao
        val id = newsID
        articleViewModel(getPost = { newsDao.getSingleNews(id).toNews() }, dependencies.getArticleUseCase)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        ArticlePage(viewModel, onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() })
    }
}
