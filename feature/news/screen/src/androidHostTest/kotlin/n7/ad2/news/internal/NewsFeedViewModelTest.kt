package n7.ad2.news.internal

import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class NewsFeedViewModelTest {

    private val asked = mutableListOf<Int>()
    private var answer: suspend (page: Int) -> List<News> = { page -> List(15) { post((page - 1) * 15 + it, isOfficial = it == 0) } }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private var now = Instant.fromEpochSeconds(1_798_210_800)

    private fun viewModel() = NewsFeedViewModel({ now }) { page ->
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

    /** Their dates are slow to write, and it happened in the middle of a scroll. */
    @Test
    fun `the posts that are already in the list are not made anew for the next page`() {
        val viewModel = viewModel()
        val before = viewModel.state.value.posts
        viewModel.loadMore()
        val after = viewModel.state.value.posts
        assertEquals(30, after.size)
        before.forEachIndexed { index, post -> assertSame(post, after[index]) }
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

    /** The site has [fresh] posts above the ones it had. */
    private fun publish(fresh: Int) {
        val old = answer
        answer = { page -> List(15) { (page - 1) * 15 + it }.map { place -> if (place < fresh) post(1000 + place) else old((place - fresh) / 15 + 1)[(place - fresh) % 15] } }
    }

    @Test
    fun `new posts come above the old ones when the list is shown later`() {
        val viewModel = viewModel()
        viewModel.loadMore()
        publish(fresh = 2)
        viewModel.refresh()
        assertEquals("the list is not old yet", listOf(1, 2), asked)

        now += 61.seconds
        viewModel.refresh()
        assertEquals(listOf("Post 1000", "Post 1001") + List(30) { "Post $it" }, viewModel.titles())
        assertEquals(listOf(1, 2, 1), asked)
    }

    @Test
    fun `after a long time the list begins anew and an open post is still known`() {
        val viewModel = viewModel()
        val opened = viewModel.state.value.posts[3].id
        publish(fresh = 40)
        now += 3600.seconds
        viewModel.refresh()
        viewModel.loadMore()
        assertEquals(List(30) { "Post ${1000 + it}" }, viewModel.titles())
        assertEquals("Post 3", viewModel.post(opened).title)
    }

    @Test
    fun `a filter picked while the list is read again finds its posts`() {
        val online = answer
        val viewModel = viewModel()
        val slow = CompletableDeferred<List<News>>()
        now += 61.seconds
        answer = { slow.await() }
        viewModel.refresh()
        answer = online
        viewModel.setFilter(NewsFilter.OFFICIAL)
        slow.complete(List(15) { post(it, isOfficial = it == 0) })
        assertFalse(viewModel.state.value.isLoading)
        assertEquals(10, viewModel.titles().size)
    }

    @Test
    fun `a rare filter has its posts after a long time too`() {
        val viewModel = viewModel()
        viewModel.setFilter(NewsFilter.OFFICIAL)
        publish(fresh = 40)
        now += 3600.seconds
        viewModel.refresh()
        assertFalse(viewModel.state.value.isLoading)
        assertEquals(List(10) { "Post ${it * 15}" }, viewModel.titles())
    }

    @Test
    fun `the old posts stay when the internet is gone`() {
        val viewModel = viewModel()
        answer = { throw IOException("no internet") }
        now += 61.seconds
        viewModel.refresh()
        assertEquals(15, viewModel.titles().size)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `the page of a post is told about the post by its address`() {
        val viewModel = viewModel()
        assertEquals("Post 7", viewModel.post(viewModel.state.value.posts[7].id).title)
    }
}
