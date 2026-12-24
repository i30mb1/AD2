package n7.ad2.news.internal

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import n7.ad2.items.domain.model.News
import n7.ad2.news.api.NewsFilter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class NewsFeedViewModelTest {

    private val asked = mutableListOf<Int>()
    private var answer: (page: Int) -> List<News> = { page -> List(15) { post((page - 1) * 15 + it, isOfficial = it == 0) } }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = NewsFeedViewModel { page ->
        asked += page
        answer(page)
    }

    private fun NewsFeedViewModel.titles() = state.value.posts.map { it.title }

    @Test
    fun `the next page is loaded when the end of the list is near`() {
        val viewModel = viewModel()
        assertEquals(List(15) { "Post $it" }, viewModel.titles())
        assertFalse(viewModel.state.value.isLoading)

        val posts = LoadedPosts(viewModel.state.value.posts, viewModel::loadMore)
        assertEquals("Post 3", posts[3].title)
        assertEquals(listOf(1), asked)

        assertEquals("Post 12", posts[12].title)
        assertEquals(listOf(1, 2), asked)
        assertEquals(List(30) { "Post $it" }, viewModel.titles())
    }

    @Test
    fun `a filter with rare posts loads pages until there is something to show`() {
        val viewModel = viewModel()

        viewModel.setFilter(NewsFilter.OFFICIAL)

        assertEquals(List(10) { "Post ${it * 15}" }, viewModel.titles())
        assertEquals((1..10).toList(), asked)
        assertFalse(viewModel.state.value.isLoading)

        viewModel.setFilter(NewsFilter.PRESS)
        assertEquals(140, viewModel.titles().size)
        assertEquals((1..10).toList(), asked)
    }

    @Test
    fun `a post that has moved to the next page is in the list once`() {
        answer = { page -> List(15) { post((page - 1) * 14 + it) } }
        val viewModel = viewModel()

        viewModel.loadMore()

        assertEquals(List(29) { "Post $it" }, viewModel.titles())
    }

    @Test
    fun `nothing is asked for after the last page`() {
        answer = { page -> if (page == 1) listOf(post(1)) else emptyList() }
        val viewModel = viewModel()

        viewModel.loadMore()
        viewModel.setFilter(NewsFilter.OFFICIAL)

        assertEquals(listOf(1, 2), asked)
        assertEquals(emptyList<String>(), viewModel.titles())
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun `without the internet there is the reason and the page can be asked for again`() {
        val online = answer
        answer = { throw IOException("no internet") }
        val viewModel = viewModel()
        assertEquals("no internet", viewModel.state.value.error?.message)
        assertFalse(viewModel.state.value.isLoading)
        assertTrue(viewModel.titles().isEmpty())

        answer = online
        viewModel.retry()

        assertNull(viewModel.state.value.error)
        assertEquals(15, viewModel.titles().size)
        assertEquals(listOf(1, 1), asked)
    }

    @Test
    fun `the page of a post is told about the post by its address`() {
        val viewModel = viewModel()
        assertEquals("Post 7", viewModel.post(viewModel.state.value.posts[7].id).title)
    }
}
