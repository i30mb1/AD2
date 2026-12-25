package n7.ad2.streams.internal.model

import n7.ad2.streams.api.VideoSize
import org.junit.Assert.assertEquals
import org.junit.Test

internal class QualityTest {

    @Test
    fun `the biggest is the first after the automatic one, the same size is there once`() {
        val sizes = listOf(VideoSize(480, 30f, "a"), VideoSize(720, 30f, "b"), VideoSize(0, 0f, "sound"), VideoSize(1080, 59.94f, "c"), VideoSize(720, 60f, "d"), VideoSize(480, -1f, "e"))

        val list = qualities(sizes, auto = "Auto")

        assertEquals(listOf("Auto", "1080p60", "720p60", "720p", "480p"), list.map { it.label })
        assertEquals(listOf(null, "c", "d", "b", "a"), list.map { it.size?.key })
    }
}
