package n7.ad2.streams.internal.stream.compose

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.Dispatchers
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.streams.api.StreamPage
import n7.ad2.streams.api.StreamPip
import n7.ad2.streams.api.StreamPlayer
import n7.ad2.streams.api.Streams
import n7.ad2.streams.api.VideoSize
import n7.ad2.streams.internal.PhoneFake
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val UPRIGHT = "w390dp-h844dp-xhdpi"
private const val ON_SIDE = "w734dp-h393dp-land-xhdpi"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = ON_SIDE)
// the real width of the texts
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class StreamPageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class PlayerFake : StreamPlayer {
        val calls = mutableListOf<String>()
        override var sizes by mutableStateOf(emptyList<VideoSize>())

        @Composable
        override fun Video(modifier: Modifier) = Box(modifier.testTag("video"))
        override fun open(url: String) { calls += "open ${url.substringBefore('?').substringAfterLast('/')}" }
        override fun pick(size: VideoSize?) { calls += "pick ${size?.key}" }
        override fun play() { calls += "play" }
        override fun pause() { calls += "pause" }
        override fun release() { calls += "release" }
    }

    private val player = PlayerFake()
    private val phone = PhoneFake { request ->
        if ("gql" in request.url) {
            """{"data":{"streamPlaybackAccessToken":{"value":"token","signature":"sig"}}}"""
        } else {
            """{"data":[{"user_login":"dota2ti","user_name":"Dota2TI","viewer_count":48250,"started_at":"2026-01-01T10:00:00Z"}]}"""
        }
    }
    private var login by mutableStateOf<String?>("dota2ti")
    private var backs = 0

    /** @param camera the width of its island at the start of the screen, in pixels */
    private fun show(chatMode: String, hasUprightLook: Boolean = true, camera: Int = 0, pip: StreamPip? = null) {
        phone.chatMode = chatMode
        val viewModel = Streams(phone, Dispatchers.Unconfined).pageViewModel()
        val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(camera, 0, 0, 0)).build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                AppTheme(isDarkTheme = true) { login?.let { StreamPage(it, viewModel, { player }, onBack = { backs++ }, pip = pip, hasUprightLook = hasUprightLook) } }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot()
    private fun video() = compose.onNodeWithTag("video", useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun `the player goes while the page is seen and is released with it`() {
        show("PANEL")
        assertEquals(listOf("play", "open dota2ti.m3u8"), player.calls)

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        assertEquals(listOf("pause", "play"), player.calls.drop(2))

        login = "other"
        compose.waitForIdle()
        login = null
        compose.waitForIdle()
        assertEquals(listOf("open other.m3u8", "release"), player.calls.drop(4))
    }

    @Test
    fun `a quality is picked from the sizes of the stream`() {
        show("OFF")
        player.sizes = listOf(VideoSize(720, 60f, "b"), VideoSize(1080, 60f, "a"))
        compose.onNodeWithText("AUTO").performClick()
        compose.onNodeWithText("1080p60").performClick()
        compose.waitForIdle()

        assertEquals("pick a", player.calls.last())
        compose.onNodeWithText("Quality", ignoreCase = true).assertDoesNotExist()
        compose.onNodeWithText("1080p60").assertIsDisplayed().performClick()
        compose.onNodeWithText("Auto").performClick()
        assertEquals("pick null", player.calls.last())
    }

    @Test
    fun `the controls go away by themselves and come back with a touch`() {
        show("OFF")
        compose.onNodeWithText("LIVE").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("LIVE").assertDoesNotExist()

        compose.onNodeWithTag("video", useUnmergedTree = true).performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("LIVE").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
        compose.onNodeWithContentDescription("Picture in picture").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = UPRIGHT)
    fun `an upright page has the video at the top and the chat under it`() {
        show("PANEL")
        val video = video()
        assertEquals(390f, video.width.value, 1f)
        assertEquals(390f * 9 / 16, (video.bottom - video.top).value, 1f)
        val waiting = bounds("Waiting for messages…")
        assertTrue("$waiting", waiting.top > video.bottom && waiting.top > bounds("Panel").bottom && bounds("Panel").top > video.bottom)
        assertEquals("the button is at the margin", 390f - 12f, bounds("AUTO").right.value, 1f)

        // the bar is not over the video, so it stays
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("AUTO").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()

        compose.onNodeWithText("Off").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Waiting for messages…").assertDoesNotExist()
        assertEquals("OFF", phone.chatMode)
    }

    @Test
    @Config(qualifiers = UPRIGHT)
    fun `Android has one look for every window`() {
        show("OFF", hasUprightLook = false)
        assertEquals(844f, video().bottom.value, 0f)
    }

    @Test
    fun `on its side the chat is beside the video and every button has its place`() {
        show("PANEL")
        val video = video()
        assertTrue(bounds("Waiting for messages…").left > video.right)
        assertTrue("${bounds("AUTO")}", bounds("AUTO").right < video.right && bounds("AUTO").width.value > 30f)
        compose.onNodeWithText("48.3K", substring = true).assertIsDisplayed()
    }

    @Test
    fun `beside the chat the video is not under the camera`() {
        show("PANEL", camera = 118)
        assertEquals(59f, video().left.value, 0.5f)
        val back = compose.onNodeWithContentDescription("Back")
        assertEquals("the button is moved once", 59f + 8f, back.getUnclippedBoundsInRoot().left.value, 0.5f)
        val live = bounds("LIVE").left

        compose.onNodeWithText("Off").performClick()
        compose.waitForIdle()
        assertEquals("alone it takes the whole screen", 0f, video().left.value, 0f)
        assertEquals(59f + 8f, back.getUnclippedBoundsInRoot().left.value, 0.5f)
        assertEquals("the bar was moved once too", live.value, bounds("LIVE").left.value, 0.5f)
    }

    @Test
    fun `in picture in picture the video takes the whole window`() {
        show("PANEL", camera = 118, pip = StreamPip(isOn = true, onClick = {}))
        assertEquals(0f, video().left.value, 0f)
    }

    /** With a large text there is no line for all of them: none is squeezed, some go to the next one. */
    private fun assertEveryButtonIsWhole(width: Int) {
        show("PANEL", pip = StreamPip(isOn = false, onClick = {}))
        val buttons = listOf("Строка", "Панель", "Выкл", "АВТО")
        val lines = buttons.map { text ->
            val results = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            results.single().lineCount
        }
        assertEquals(buttons.map { 1 }, lines)
        buttons.forEach { assertTrue("$it ${bounds(it)}", bounds(it).left.value >= 12 && bounds(it).right.value <= width - 11) }
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h560dp-xhdpi", fontScale = 1.2f)
    fun `the smallest phone has room for every button`() = assertEveryButtonIsWhole(320)

    @Test
    @Config(qualifiers = "ru-w320dp-h560dp-xhdpi", fontScale = 1.6f)
    fun `the smallest phone with a large text has room for every button`() = assertEveryButtonIsWhole(320)

    @Test
    @Config(qualifiers = "ru-w390dp-h844dp-xhdpi", fontScale = 2f)
    fun `a phone with the largest text has room for every button`() = assertEveryButtonIsWhole(390)
}
