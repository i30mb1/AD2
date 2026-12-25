package n7.ad2.streams.internal.data

import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.streams.api.StreamsRequest

/** Dota 2 on Twitch. */
private const val GAME = 29595
private const val HELIX = "https://api.twitch.tv/helix/streams"
private const val CLIENT_ID = "gp762nuuoqcoxypju8c569th9wz7q5"
private const val ACCESS_TOKEN = "6qla87p9en5fcye3aucbb04xrwx4z3"
private const val WEB_CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko"
private const val MAX_PAGE = 100

/** Everything here fails when there is no internet or Twitch answers something else. */
internal class TwitchApi(private val phone: StreamsPhone, private val io: CoroutineDispatcher) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        // a stream without a title does not take the whole list with it
        coerceInputValues = true
    }

    /** @param language a Twitch code ("ru", "en"), null - in every language */
    suspend fun streams(first: Int = MAX_PAGE, after: String = "", language: String? = null): Streams =
        helix("game_id=$GAME&first=$first&after=${encoded(after)}" + if (language == null) "" else "&language=$language")

    /** Null when the channel is offline. */
    suspend fun stream(login: String): Stream? = helix("user_login=${encoded(login)}").list.firstOrNull()

    private suspend fun helix(query: String): Streams = withContext(io) {
        json.decodeFromString(phone.load(StreamsRequest("$HELIX?$query", mapOf("client-id" to CLIENT_ID, "Authorization" to "Bearer $ACCESS_TOKEN"))))
    }

    /** The list of the stream in all its sizes, the player opens it. It is good for a few minutes. */
    suspend fun videoUrl(login: String): String = withContext(io) {
        val body = json.encodeToString(StreamGQLRequest(variables = Variables(streamerName = login)))
        val answer: StreamGQLData = json.decodeFromString(phone.load(StreamsRequest("https://gql.twitch.tv/gql", mapOf("Client-ID" to WEB_CLIENT_ID), body)))
        val token = answer.data.streamPlaybackAccessToken
        check(token.value.isNotEmpty()) { "no channel $login" }
        val number = Random.nextInt(1_000_000)
        "https://usher.ttvnw.net/api/channel/hls/$login.m3u8?player=twitchweb&token=${encoded(token.value)}&sig=${token.signature}&allow_audio_only=true&allow_source=true&type=any&p=$number"
    }
}

/** A value inside of an address. */
internal fun encoded(value: String): String = buildString {
    value.encodeToByteArray().forEach { byte ->
        val char = byte.toInt().toChar()
        when (char) {
            in 'a'..'z', in 'A'..'Z', in '0'..'9', '.', '-', '*', '_' -> append(char)
            ' ' -> append('+')
            else -> append('%').append(byte.toHexString(HexFormat.UpperCase))
        }
    }
}
