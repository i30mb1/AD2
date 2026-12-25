package n7.ad2.streams.internal

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import n7.ad2.streams.api.StreamsRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
internal class OkHttpStreamsTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val preferences = context.getSharedPreferences("streams", Context.MODE_PRIVATE)
    private val phone = OkHttpStreams(context) { OkHttpClient() }
    private val asked = mutableListOf<String>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            val headers = exchange.requestHeaders
            asked += "${exchange.requestMethod} ${exchange.requestURI} ${headers.getFirst("Client-ID")} ${headers.getFirst("Content-Type")} ${exchange.requestBody.readBytes().decodeToString()}"
            val answer = "привет".toByteArray()
            exchange.sendResponseHeaders(if (exchange.requestURI.path == "/lost") 404 else 200, answer.size.toLong())
            exchange.responseBody.use { it.write(answer) }
        }
        start()
    }
    private val host = "http://127.0.0.1:${server.address.port}"

    @After
    fun tearDown() = server.stop(0)

    @Test
    fun `the way of the chat is where the older versions kept it`() {
        assertNull(phone.chatMode)
        preferences.edit { putString("chat_density", "OFF") }
        assertEquals("OFF", phone.chatMode)

        phone.chatMode = "PANEL"

        assertEquals("PANEL", phone.chatMode)
        assertEquals(mapOf("chat_mode" to "PANEL"), preferences.all)
    }

    @Test
    fun `a request is sent as it is`() = runBlocking {
        assertEquals("привет", phone.load(StreamsRequest("$host/list?after=a%3D", mapOf("Client-ID" to "me"))))
        phone.load(StreamsRequest("$host/gql", mapOf("Client-ID" to "me"), body = """{"a":"ы"}"""))
        assertEquals(listOf("GET /list?after=a%3D me null ", """POST /gql me application/json {"a":"ы"}"""), asked)
    }

    @Test
    fun `an answer that is not a good one is a failure`() = runBlocking {
        assertEquals("HTTP 404 Not Found", runCatching { phone.load(StreamsRequest("$host/lost")) }.exceptionOrNull()?.message)
    }
}
