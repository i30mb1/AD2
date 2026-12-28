package n7.ad2.streams.internal.stream.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The names in the chat are read on a dark panel and over the video. */
class ReadableColorTest {

    @Test
    fun `the darkest names are made light enough to be read`() {
        listOf(Color.Black, Color(0xFF00008B), Color(0xFF8B0000), Color.Blue).forEach { picked ->
            val shown = readableColor(picked.toArgb())
            assertTrue("$picked is shown as $shown of ${shown.luminance()}", shown.luminance() >= 0.35f)
        }
    }

    @Test
    fun `a light name keeps its color and a name without one is white`() {
        assertEquals(Color.Yellow, readableColor(Color.Yellow.toArgb()))
        assertEquals(Color.White, readableColor(null))
    }
}
