package n7.ad2.streams.internal.data

import org.junit.Assert.assertEquals
import org.junit.Test

internal class PlaylistTest {

    @Test
    fun `the sizes of the video are read, the sound alone is not one of them`() {
        val playlist = """
            #EXTM3U
            #EXT-X-TWITCH-INFO:NODE="video-edge",MANIFEST-NODE-TYPE="weaver",SERVER-TIME="1790000000.12"
            #EXT-X-MEDIA:TYPE=VIDEO,GROUP-ID="chunked",NAME="1080p60 (source)",AUTOSELECT=YES,DEFAULT=YES
            #EXT-X-STREAM-INF:BANDWIDTH=8534030,RESOLUTION=1920x1080,CODECS="avc1.64002A,mp4a.40.2",VIDEO="chunked",FRAME-RATE=60.000
            https://video/1080.m3u8
            #EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=1,BANDWIDTH=1427999,CODECS="avc1.4D401F,mp4a.40.2",RESOLUTION=852x480,VIDEO="480p30",FRAME-RATE=30.000
            https://video/480.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=230000,RESOLUTION=284x160
            https://video/160.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=160000,CODECS="mp4a.40.2",VIDEO="audio_only"
            https://video/audio.m3u8
        """.trimIndent().replace("\n", "\r\n")

        assertEquals(listOf(PlaylistSize(1920, 1080, 60f, 8534030), PlaylistSize(852, 480, 30f, 1427999), PlaylistSize(284, 160, 0f, 230000)), sizesOf(playlist))
    }

    @Test
    fun `a broken list has no sizes`() {
        val lines = listOf("", "<html>", "#EXT-X-STREAM-INF:", "#EXT-X-STREAM-INF:RESOLUTION=x,BANDWIDTH=1", "#EXT-X-STREAM-INF:RESOLUTION=1x2x3,BANDWIDTH=1", "#EXT-X-STREAM-INF:RESOLUTION=99999999999x1080,BANDWIDTH=5", "#EXT-X-STREAM-INF:RESOLUTION=1920x1080")
        assertEquals(emptyList<PlaylistSize>(), sizesOf(lines.joinToString("\n")))
    }
}
