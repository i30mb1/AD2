package n7.ad2.streams.internal

import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import n7.ad2.streams.internal.data.Pagination
import n7.ad2.streams.internal.data.Stream
import n7.ad2.streams.internal.data.Streams
import n7.ad2.streams.internal.model.StreamsLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class StreamsViewModelTest {

    private val asked = mutableListOf<String>()
    private var answer: suspend (after: String, language: String?) -> Streams = { after, language ->
        when (after) {
            "" -> page("${language ?: "all"} 1", "${language ?: "all"} 2", next = "two")
            "two" -> page("${language ?: "all"} 2", "${language ?: "all"} 3", next = "")
            else -> error("there is no $after")
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun page(vararg logins: String, next: String) = Streams(logins.map { Stream(userLogin = it) }, Pagination(next))

    private var now = Instant.fromEpochSeconds(1_798_210_800)

    private fun viewModel() = StreamsViewModel({ now }) { first, after, language ->
        asked += "$first $after $language"
        answer(after, language)
    }

    private fun StreamsViewModel.logins() = state.value.streams.map { it.streamerName }

    @Test
    fun `the next page goes on from the last one and a stream that has moved is in the list once`() {
        val viewModel = viewModel()
        assertEquals(listOf("all 1", "all 2"), viewModel.logins())
        assertFalse(viewModel.state.value.isLoading)

        viewModel.loadMore()
        assertEquals(listOf("all 1", "all 2", "all 3"), viewModel.logins())

        viewModel.loadMore()
        assertEquals("after the last page there is nothing to ask for", listOf("99  null", "33 two null"), asked)
    }

    @Test
    fun `a page is asked for once while it is on its way`() {
        val viewModel = viewModel()
        val slow = CompletableDeferred<Streams>()
        answer = { _, _ -> slow.await() }

        repeat(3) { viewModel.loadMore() }
        assertTrue(viewModel.state.value.isLoadingMore)
        assertEquals(2, asked.size)

        slow.complete(page("all 9", next = ""))
        assertFalse(viewModel.state.value.isLoadingMore)
        assertEquals(listOf("all 1", "all 2", "all 9"), viewModel.logins())
    }

    @Test
    fun `another language drops what was loading, the old list stays until the new one is here`() {
        val viewModel = viewModel()
        val online = answer
        val late = CompletableDeferred<Streams>()
        val russian = CompletableDeferred<Streams>()
        answer = { _, language -> if (language == null) late.await() else russian.await() }
        viewModel.loadMore()

        viewModel.setLanguage(StreamsLanguage.RUSSIAN)
        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isLoadingMore)
        assertEquals(listOf("all 1", "all 2"), viewModel.logins())

        late.complete(page("late", next = "late"))
        assertEquals(listOf("all 1", "all 2"), viewModel.logins())
        russian.complete(page("ru 1", next = "two"))
        assertEquals(listOf("ru 1"), viewModel.logins())

        answer = online
        viewModel.loadMore()
        assertEquals(listOf("ru 1", "ru 2", "ru 3"), viewModel.logins())
        viewModel.setLanguage(StreamsLanguage.RUSSIAN)
        assertEquals(listOf("99  null", "33 two null", "99  ru", "33 two ru"), asked)
    }

    @Test
    fun `without the internet there is the reason and the list can be asked for again`() {
        val online = answer
        answer = { _, _ -> throw IOException("no internet") }
        val viewModel = viewModel()
        assertEquals("no internet", viewModel.state.value.error?.message)
        assertFalse(viewModel.state.value.isLoading)

        answer = online
        viewModel.retry()
        assertNull(viewModel.state.value.error)
        assertEquals(listOf("all 1", "all 2"), viewModel.logins())
    }

    @Test
    fun `an old list is read again in its place`() {
        val viewModel = viewModel()
        viewModel.refresh()
        assertEquals(1, asked.size)

        val fresh = CompletableDeferred<Streams>()
        answer = { _, _ -> fresh.await() }
        now += 61.seconds
        viewModel.refresh()
        assertEquals("the old ones stay until then", listOf("all 1", "all 2"), viewModel.logins())
        assertFalse(viewModel.state.value.isLoading)
        fresh.complete(page("new", "all 1", next = "more"))
        assertEquals(listOf("new", "all 1"), viewModel.logins())

        answer = { _, _ -> page("all 7", next = "") }
        viewModel.loadMore()
        assertEquals(listOf("new", "all 1", "all 7"), viewModel.logins())
        assertEquals(listOf("99  null", "99  null", "33 more null"), asked)
    }

    @Test
    fun `what was loaded after the first page stays when the list is read again`() {
        val viewModel = StreamsViewModel({ now }) { first, after, _ ->
            asked += after
            val from = if (after.isEmpty()) 0 else after.toInt()
            page(*Array(first) { "login ${from + it}" }, next = "${from + first}")
        }
        viewModel.loadMore()
        now += 61.seconds
        viewModel.refresh()

        assertEquals(List(132) { "login $it" }, viewModel.logins())
        viewModel.loadMore()
        assertEquals(listOf("", "99", "", "132"), asked)
    }

    @Test
    fun `an old list stays when the internet is gone`() {
        val viewModel = viewModel()
        answer = { _, _ -> throw IOException("no internet") }
        now += 61.seconds
        viewModel.refresh()
        assertEquals(listOf("all 1", "all 2"), viewModel.logins())
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `the list stays when its next page does not come`() {
        val viewModel = viewModel()
        answer = { _, _ -> throw IOException("no internet") }
        repeat(2) { viewModel.loadMore() }

        assertEquals(listOf("all 1", "all 2"), viewModel.logins())
        assertFalse(viewModel.state.value.isLoadingMore)
        assertNull(viewModel.state.value.error)
        assertEquals("it is not asked for again and again", 2, asked.size)
    }
}
