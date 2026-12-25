package n7.ad2.streams.internal.stream

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import n7.ad2.streams.internal.PhoneFake
import n7.ad2.streams.internal.data.TwitchApi
import n7.ad2.streams.internal.model.ChatMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class StreamViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private var viewers = 10
    private var isOnline = true
    private val phone = PhoneFake { request ->
        when {
            !isOnline -> throw IOException("no internet")
            "gql" in request.url -> """{"data":{"streamPlaybackAccessToken":{"value":"token","signature":"sig"}}}"""
            "offline" in request.url -> """{"data":[]}"""
            else -> """{"data":[{"user_login":"dota2ti","user_name":"Dota2TI","viewer_count":$viewers,"started_at":"2026-12-25T10:00:00Z"}]}"""
        }
    }

    private fun viewModel() = StreamViewModel(phone, TwitchApi(phone, dispatcher), dispatcher)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun check(test: suspend TestScope.() -> Unit) = scope.runTest {
        test()
        // the info is asked for as long as the page lives
        scope.testScheduler.runCurrent()
    }

    private fun StreamViewModel.isGone() = androidx.lifecycle.ViewModelStore().also { it.put("page", this) }.clear()

    @Test
    fun `the page knows the video and how many people watch it now`() = check {
        val viewModel = viewModel()
        viewModel.load("dota2ti")
        testScheduler.advanceTimeBy(1_000)
        assertTrue(viewModel.url.value, viewModel.url.value.startsWith("https://usher.ttvnw.net/api/channel/hls/dota2ti.m3u8?"))
        assertEquals("Dota2TI", viewModel.info.value?.displayName)
        assertEquals(1_798_192_800_000, viewModel.info.value?.startedAtMillis)

        viewers = 20
        testScheduler.advanceTimeBy(60_000)
        assertEquals(20, viewModel.info.value?.viewers)

        isOnline = false
        testScheduler.advanceTimeBy(60_000)
        assertEquals("the last known", 20, viewModel.info.value?.viewers)

        isOnline = true
        viewModel.load("offline")
        testScheduler.advanceTimeBy(1_000)
        assertNull(viewModel.info.value)
        viewModel.isGone()
    }

    @Test
    fun `the video that did not come is asked for again until it is here`() = check {
        isOnline = false
        val viewModel = viewModel()
        viewModel.load("dota2ti")
        testScheduler.advanceTimeBy(10_000)
        assertEquals("", viewModel.url.value)
        val asked = phone.requests.count { "gql" in it.url }
        assertTrue("$asked times in ten seconds", asked in 2..5)

        isOnline = true
        testScheduler.advanceTimeBy(31_000)
        assertTrue(viewModel.url.value, "dota2ti.m3u8" in viewModel.url.value)
        viewModel.isGone()
    }

    @Test
    fun `the chat comes back after a break and is left when nobody looks`() = check {
        var closed = 0
        phone.socket = {
            flow {
                emit(":a!a@a.tmi.twitch.tv PRIVMSG #ch :${phone.hellos.size}")
                if (phone.hellos.size < 3) throw IOException("dropped") else awaitCancellation()
            }.onCompletion { closed++ }
        }
        val viewModel = viewModel()
        viewModel.load("dota2ti")
        val panel = launch { viewModel.chatLog.collect {} }

        testScheduler.advanceTimeBy(500)
        assertEquals(1, phone.hellos.size)
        testScheduler.advanceTimeBy(1_000)
        assertEquals(2, phone.hellos.size)
        testScheduler.advanceTimeBy(2_000)
        assertEquals(3, phone.hellos.size)
        assertEquals(listOf("1", "2", "3"), viewModel.chatLog.value.map { it.message.text })

        panel.cancel()
        testScheduler.advanceTimeBy(4_000)
        assertEquals(2, closed)
        testScheduler.advanceTimeBy(7_000)
        assertEquals(3, closed)
        viewModel.isGone()
    }

    @Test
    fun `the way of the chat is kept`() {
        phone.chatMode = "HIGH"
        val viewModel = viewModel()
        assertEquals(ChatMode.TICKER, viewModel.chatMode.value)

        viewModel.setChatMode(ChatMode.PANEL)

        assertEquals("PANEL", phone.chatMode)
        assertEquals(ChatMode.PANEL, viewModel().chatMode.value)
    }
}
