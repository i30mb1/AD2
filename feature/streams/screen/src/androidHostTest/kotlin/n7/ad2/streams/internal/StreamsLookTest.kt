package n7.ad2.streams.internal

import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.streams.internal.data.Stream
import n7.ad2.streams.internal.model.StreamsLanguage
import n7.ad2.streams.internal.model.toVO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class StreamsLookTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(title: String = "Star Series Season 5") {
        val streams = List(3) { Stream(title = title, userLogin = "login$it", userName = "Name $it", language = if (it == 1) "ru" else "", thumbnailUrl = "https://t/$it-{width}x{height}.jpg") }
        compose.setContent {
            AppTheme(isDarkTheme = true) { StreamsScreen(StreamsViewModel.State(streams.map { it.toVO() }), StreamsLanguage.ALL, {}, {}, {}, {}, openPart = { 1f }) }
        }
    }

    private fun bounds(text: String, isWhole: Boolean = false) = compose.onNodeWithText(text, useUnmergedTree = !isWhole).getUnclippedBoundsInRoot()

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `on a lying phone the name of the first streamer is seen at once`() {
        show()
        assertTrue("${bounds("Name 0")} is under the screen", bounds("Name 0").bottom <= 372.dp)
    }

    @Test
    @Config(qualifiers = "ru-w1024dp-h768dp-land-mdpi")
    fun `on a lying iPad the streams are not wider than the eyes read`() {
        show()
        assertEquals(840f, bounds("Name 2", isWhole = true).width.value, 1f)
    }

    @Test
    @Config(qualifiers = "ru-w768dp-h1024dp-mdpi")
    fun `on an upright iPad the first picture stays large`() {
        show()
        assertEquals(744f, bounds("Name 2", isWhole = true).width.value, 1f)
        assertTrue("the name is under the picture", bounds("Name 0").top > (744 * 9 / 16).dp)
    }

    @Test
    fun `the frame of the language is not higher than the name beside it`() {
        show()
        assertTrue("${bounds("RU")} beside ${bounds("Name 1")}", bounds("RU").height <= bounds("Name 1").height)
    }

    @Test
    fun `a command is not parted from its mark at the end of a line`() {
        val title = "delay 120s !tg !gta !wb !mlbb !bb !tg !gta !wb"
        // some of these widths break the line right after the mark
        val shown = Stream(title = title).toVO().title
        val lines = (40..200).flatMap { width -> linesOf(shown, width) }
        assertEquals(emptyList<String>(), lines.filter { it.trim().endsWith("!") }.distinct())
        assertEquals("a line is broken only where the next word does not fit", emptyList<String>(), (60..200).flatMap { width -> brokenTooEarly(shown, width) }.distinct())
        assertEquals("the marks without a word are left alone", "ЧЕМПИОН МИРА!! !", Stream(title = "ЧЕМПИОН МИРА!! !").toVO().title)
    }

    private val paint = TextPaint().apply { textSize = 12f }

    private fun brokenTooEarly(text: String, width: Int): List<String> =
        linesOf(text, width).zipWithNext().filter { (line, next) -> paint.measureText("${line.trimEnd()} ${next.substringBefore(' ')}") <= width }.map { (line, next) -> "$line|$next" }

    private fun linesOf(text: String, width: Int): List<String> {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).build()
        return (0 until layout.lineCount).map { text.substring(layout.getLineStart(it), layout.getLineEnd(it)) }
    }

    @Test
    fun `only the large picture is asked for in a large size`() {
        val stream = Stream(thumbnailUrl = "https://t/a-{width}x{height}.jpg").toVO()
        assertEquals("https://t/a-640x360.jpg", stream.imageUrl)
        assertEquals("https://t/a-1280x720.jpg", stream.largeImageUrl)
    }
}
