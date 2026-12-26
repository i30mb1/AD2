package n7.ad2.core.ui

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal class PictureSizeTest {

    @Test
    fun `a large picture is made as small as its place`() =
        assertEquals(IntSize(320, 180), shrunk(picture = IntSize(1920, 1080), place = IntSize(320, 180)))

    /** The place is filled: what does not fit is cut off, so both sides must be enough. */
    @Test
    fun `a wide picture in a square place keeps the height of the place`() =
        assertEquals(IntSize(356, 200), shrunk(picture = IntSize(1920, 1080), place = IntSize(200, 200)))

    @Test
    fun `a small picture stays as it is`() =
        assertEquals(IntSize(88, 64), shrunk(picture = IntSize(88, 64), place = IntSize(300, 220)))

    /** The height of a picture in an article is known only from the picture. */
    @Test
    fun `an unknown side does not matter`() {
        assertEquals(IntSize(960, 540), shrunk(picture = IntSize(1920, 1080), place = IntSize(960, 0)))
        assertEquals(IntSize(1920, 1080), shrunk(picture = IntSize(1920, 1080), place = IntSize(0, 0)))
    }

    @Test
    fun `the pictures seen long ago make room for the new ones`() {
        val kept = Recent<String>(limit = 10) { it.length }
        kept["a"] = "aaaa"
        kept["b"] = "bbbb"
        // is looked at again
        assertEquals("aaaa", kept["a"])
        kept["c"] = "cccc"
        assertNull(kept["b"])
        assertEquals("aaaa", kept["a"])
        assertEquals("cccc", kept["c"])
    }

    @Test
    fun `the same picture of another size is counted once`() {
        val kept = Recent<String>(limit = 10) { it.length }
        kept["a"] = "aaaa"
        repeat(3) { kept["b"] = "bbbbb" }
        assertEquals("aaaa", kept["a"])
    }

    @Test
    fun `one that is larger than the whole room is still shown`() {
        val kept = Recent<String>(limit = 2) { it.length }
        kept["a"] = "aaaa"
        assertEquals("aaaa", kept["a"])
    }
}
