package n7.ad2.streams.internal.data

import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import n7.ad2.streams.internal.PhoneFake
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class TwitchApiTest {

    private val phone = PhoneFake()
    private val api = TwitchApi(phone, Dispatchers.Unconfined)
    private fun url() = phone.requests.last().url

    @Test
    fun `a page is asked for by the language and the place where the last one ended`() = runBlocking {
        api.streams(99)
        assertEquals("https://api.twitch.tv/helix/streams?game_id=29595&first=99&after=", url())
        api.streams(33, "eyJi/+I9==", "ru")
        assertEquals("https://api.twitch.tv/helix/streams?game_id=29595&first=33&after=eyJi%2F%2BI9%3D%3D&language=ru", url())
        assertNull(phone.requests.last().body)
        assertEquals(setOf("client-id", "Authorization"), phone.requests.last().headers.keys)
    }

    @Test
    fun `an offline channel has no stream`() = runBlocking {
        phone.answer = { """{"data":[],"pagination":{}}""" }
        assertNull(api.stream("dota2ti"))
        assertEquals("https://api.twitch.tv/helix/streams?user_login=dota2ti", url())
    }

    @Test
    fun `new and empty fields do not break the list`() = runBlocking {
        phone.answer = { """{"data":[{"user_login":"a","title":null,"viewer_count":7,"new":{"x":1}},{}],"pagination":{"cursor":"next"},"total":2}""" }
        val page = api.streams()
        assertEquals(listOf(Stream(userLogin = "a", viewerCount = 7), Stream()), page.list)
        assertEquals("next", page.pagination.cursor)
    }

    @Test
    fun `the address of the video has the token Twitch gives for the channel`() = runBlocking {
        val token = """{"channel":"dota2ti","reason":"a b","list":[1,2],"ы":"*~"}"""
        phone.answer = { """{"data":{"streamPlaybackAccessToken":{"value":${"\"" + token.replace("\"", "\\\"") + "\""},"signature":"abc123","__typename":"PlaybackAccessToken"}},"extensions":{"durationMilliseconds":12}}""" }

        val video = api.videoUrl("dota2ti")

        val expected = "https://usher.ttvnw.net/api/channel/hls/dota2ti.m3u8?player=twitchweb&token=${URLEncoder.encode(token, "utf-8")}&sig=abc123&allow_audio_only=true&allow_source=true&type=any&p="
        assertEquals(expected, video.substringBefore("&p=") + "&p=")
        assertTrue(video.substringAfter("&p=").toInt() in 0 until 1_000_000)
        assertEquals("https://gql.twitch.tv/gql", url())
        assertEquals(setOf("Client-ID"), phone.requests.last().headers.keys)
        assertEquals(
            """{"extensions":{"persistedQuery":{"sha256Hash":"0828119ded1c13477966434e15800ff57ddacf13ba1911c129dc2200705b0712","version":1}},"operationName":"PlaybackAccessToken",""" +
                """"variables":{"isLive":true,"isVod":false,"login":"dota2ti","playerType":"embed","vodID":""}}""",
            phone.requests.last().body,
        )
    }

    @Test
    fun `a channel that is not there has no address`() = runBlocking {
        phone.answer = { """{"data":{"streamPlaybackAccessToken":null}}""" }
        assertTrue(runCatching { api.videoUrl("nobody") }.isFailure)
    }

    @Test
    fun `a request does not tell its key to a log`() = runBlocking {
        api.streams()
        val key = phone.requests.last().headers.getValue("Authorization")
        assertTrue(key.startsWith("Bearer "))
        assertFalse(key in "${phone.requests}")
    }
}
