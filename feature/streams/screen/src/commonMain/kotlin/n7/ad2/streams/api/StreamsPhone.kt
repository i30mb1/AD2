package n7.ad2.streams.api

import kotlinx.coroutines.flow.Flow

/** What the streams ask of the phone. */
interface StreamsPhone {

    /** How the chat goes with the video, it is kept here. Null until it is picked. */
    var chatMode: String?

    /** The text of the answer, it fails when there is none. */
    suspend fun load(request: StreamsRequest): String

    /**
     * What comes over a web socket. It is open while the flow is collected, the flow fails when the connection drops.
     *
     * @param hello is sent as soon as it is open
     * @param answer what to send back at once to a text that has come
     */
    fun talk(url: String, hello: List<String>, answer: (text: String) -> List<String>): Flow<String>
}

/**
 * With a [body], which is a JSON, it is a POST, without it a GET.
 *
 * Not a data class: there is a key in the headers and it must not get into a log.
 */
class StreamsRequest(val url: String, val headers: Map<String, String> = emptyMap(), val body: String? = null)
