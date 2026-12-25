package n7.ad2.streams.internal.chat

import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transform
import n7.ad2.streams.api.StreamsPhone

private const val CHAT_URL = "wss://irc-ws.chat.twitch.tv:443"

/**
 * Reads the chat of a channel without an account: Twitch lets anyone in as "justinfan<number>", such a user can only read.
 * The flow fails when the connection drops, collect it with a retry.
 */
internal class TwitchChat(private val phone: StreamsPhone) {

    fun messages(channel: String): Flow<ChatMessage> = flow {
        val hello = listOf(
            // the tags carry the author's color and the name as they write it
            "CAP REQ :twitch.tv/tags",
            "PASS SCHMOOPIIE",
            "NICK justinfan${Random.nextInt(10_000, 99_999)}",
            "JOIN #${channel.lowercase()}",
        )
        emitAll(phone.talk(CHAT_URL, hello, ::pongs).transform { text -> text.lineSequence().forEach { line -> TwitchChatParser.parse(line)?.let { emit(it) } } })
    }

    /** Twitch closes the connection when a ping is left without an answer. */
    private fun pongs(text: String): List<String> =
        text.lineSequence().filter { it.startsWith("PING") }.map { it.replaceFirst("PING", "PONG") }.toList()
}
