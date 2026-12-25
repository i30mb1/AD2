package n7.ad2.streams.internal.chat

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import n7.ad2.streams.internal.PhoneFake
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class TwitchChatTest {

    private val phone = PhoneFake()
    private val messages = TwitchChat(phone).messages("Dota2TI")

    @Test
    fun `a guest comes to the chat of the channel`() {
        phone.socket = { flowOf() }
        runBlocking { messages.toList() }

        val hello = phone.hellos.single()
        assertEquals(listOf("CAP REQ :twitch.tv/tags", "PASS SCHMOOPIIE", "JOIN #dota2ti"), hello.filterNot { it.startsWith("NICK") })
        assertTrue(hello[2], Regex("NICK justinfan\\d{5}").matches(hello[2]))
    }

    @Test
    fun `a text may have a few lines, not all of them are messages`() {
        phone.socket = { flowOf(":tmi.twitch.tv 001 justinfan1 :Welcome\r\n", ":a!a@a.tmi.twitch.tv PRIVMSG #ch :one\r\nPING :tmi.twitch.tv\r\n:b!b@b.tmi.twitch.tv PRIVMSG #ch :two\r\n") }
        assertEquals(listOf("one", "two"), runBlocking { messages.toList() }.map { it.text })
    }

    @Test
    fun `a ping is answered`() {
        phone.socket = { flowOf() }
        runBlocking { messages.toList() }

        assertEquals(listOf("PONG :tmi.twitch.tv"), phone.reply("PING :tmi.twitch.tv\r\n"))
        assertEquals(emptyList<String>(), phone.reply(":a!a@a.tmi.twitch.tv PRIVMSG #ch :PING\r\n"))
    }
}
