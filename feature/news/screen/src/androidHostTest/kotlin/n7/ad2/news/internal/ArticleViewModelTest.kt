package n7.ad2.news.internal

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import n7.ad2.items.domain.model.Article
import n7.ad2.items.domain.model.ArticleBlock
import n7.ad2.items.domain.model.ArticleText
import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.news.api.articleViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ArticleViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val blocks = listOf(ArticleBlock.Paragraph(listOf(ArticleText("Patch is out"))))
    private val header = ArticleViewModel.Header("Post 1", imageUrl = "", source = "PCGamesN", date = "", author = "", isOfficial = false, url = "https://steam/1")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(article: (url: String) -> Flow<Article>) = articleViewModel(
        getPost = { post(1) },
        getArticle = object : GetArticleUseCase {
            override fun invoke(url: String): Flow<Article> = article(url)
        },
    )

    @Test
    fun `what the list knows is there before the text`() = runTest(dispatcher) {
        val asked = mutableListOf<String>()
        val articles = MutableSharedFlow<Article>()
        val viewModel = viewModel { url ->
            asked += url
            articles
        }
        assertEquals(ArticleViewModel.State(header, emptyList(), isLoading = true, isError = false), viewModel.state.value)
        assertEquals(listOf("https://steam/1"), asked)

        articles.emit(Article(blocks))
        assertEquals(ArticleViewModel.State(header, blocks, isLoading = false, isError = false), viewModel.state.value)
    }

    @Test
    fun `an article that did not come can be asked for again`() {
        var isOnline = false
        val viewModel = viewModel { flow { if (isOnline) emit(Article(blocks)) else throw IOException("no internet") } }
        assertEquals(ArticleViewModel.State(header, emptyList(), isLoading = false, isError = true), viewModel.state.value)

        isOnline = true
        viewModel.load()
        assertEquals(ArticleViewModel.State(header, blocks, isLoading = false, isError = false), viewModel.state.value)
    }
}
