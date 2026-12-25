package n7.ad2.companion.server

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import n7.ad2.companion.server.GsiServer.Event
import n7.ad2.sockets.JvmListener
import org.junit.After
import org.junit.Test

internal class GsiServerTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val time = TestTimeSource()
    private val clients = mutableListOf<RawClient>()
    private lateinit var server: GsiServer

    @After
    fun tearDown() {
        clients.forEach(RawClient::close)
        scope.cancel()
    }

    @Test
    fun `packets come one after another in one connection`() = test {
        val events = events()
        val dota = client()

        dota.post(packet("first"))
        assertThat(dota.response().status).isEqualTo(200)
        assertThat(events.next()).isEqualTo(Event.Packet(packet("first")))

        dota.post(packet("second"))
        val second = dota.response()
        assertThat(second.status).isEqualTo(200)
        assertThat(second.body).isEmpty()
        assertThat(events.next()).isEqualTo(Event.Packet(packet("second")))
    }

    @Test
    fun `two packets sent at once get two answers`() = test {
        val dota = client()

        dota.send(postText(packet("first")) + postText(packet("second")))

        assertThat(dota.response().status).isEqualTo(200)
        assertThat(dota.response().status).isEqualTo(200)
    }

    @Test
    fun `an empty line between two requests is forgiven`() = test {
        val dota = client()

        dota.send(postText(packet("first")) + "\r\n" + postText(packet("second")))

        assertThat(dota.response().status).isEqualTo(200)
        assertThat(dota.response().status).isEqualTo(200)
    }

    @Test
    fun `a packet with letters of two bytes is whole`() = test {
        val events = events()
        val dota = client()

        dota.post(packet("Владимир"))

        assertThat(dota.response().status).isEqualTo(200)
        assertThat(events.next()).isEqualTo(Event.Packet(packet("Владимир")))
    }

    @Test
    fun `a slow reader gets the latest packet, what the page did is not lost`() = test {
        val browser = client()
        browser.get("/")
        browser.response()
        val dota = client()
        repeat(50) { number ->
            dota.post(packet("$number"))
            dota.response()
        }

        val events = events()

        assertThat(events.next()).isEqualTo(Event.PageOpened)
        assertThat(events.next()).isEqualTo(Event.Packet(packet("49")))
        assertThat(events.tryReceive().getOrNull()).isNull()
    }

    @Test
    fun `packets without the token of this phone are dropped`() = test {
        val events = events()
        val strangers = listOf(
            """{"auth":{"token":"wrong"},"map":{}}""",
            """{"auth":{"token":"$TOKEN "}}""",
            """{"auth":{}}""",
            """{"auth":{"token":null}}""",
            """{"auth":"$TOKEN"}""",
            """{"auth":[{"token":"$TOKEN"}]}""",
            """{"token":"$TOKEN"}""",
            """{"map":{"auth":{"token":"$TOKEN"}}}""",
            """{"chat":"\"auth\":{\"token\":\"$TOKEN\"}"}""",
            """{"auth":{"token":"$TOKEN"}""",
            """[]""",
            """not json""",
            "[".repeat(200_000),
            """{"x":${"[".repeat(200_000)}""",
            "",
        )
        val dota = client()

        for (body in strangers) {
            dota.post(body)
            assertWithMessage(body.take(60)).that(dota.response().status).isEqualTo(401)
        }
        dota.post(packet("mine"))

        assertThat(dota.response().status).isEqualTo(200)
        assertThat(events.next()).isEqualTo(Event.Packet(packet("mine")))
    }

    @Test
    fun `the token is found at any place of the packet`() = test {
        val dota = client()

        dota.post("""{ "map" : {"auth":{"token":"no"}}, "auth" : { "other": 1, "token" : "$TOKEN" } }""")

        assertThat(dota.response().status).isEqualTo(200)
    }

    @Test
    fun `garbage gets an error and the server goes on`() = test {
        val garbage = mapOf(
            "\u0016\u0003\u0001\u0002 TLS hello\r\n\r\n" to 400,
            "GET\r\n\r\n" to 400,
            "POST / HTTP/1.1\r\n${HOST}Content-Length: many\r\n\r\n" to 400,
            "POST / HTTP/1.1\r\n${HOST}Content-Length: -5\r\n\r\n" to 400,
            "POST / HTTP/1.1\r\n${HOST}Content-Length: 5\r\nContent-Length: 6\r\n\r\n" to 400,
            "POST / HTTP/1.1\r\n${HOST}no colon here\r\n\r\n" to 400,
            "POST / HTTP/1.1\r\n${HOST}Transfer-Encoding: chunked\r\n\r\n0\r\n\r\n" to 411,
            "POST / HTTP/1.1\r\n${HOST}Content-Length: ${4 * 1024 * 1024 + 1}\r\n\r\n" to 413,
            "POST / HTTP/1.1\r\n${HOST}Content-Length: 99999999999999999999\r\n\r\n" to 413,
            "GET / HTTP/1.1\r\n${HOST}X: ${"a".repeat(17 * 1024)}\r\n\r\n" to 431,
            "GET /${"a".repeat(17 * 1024)} HTTP/1.1\r\n$HOST\r\n" to 431,
            "GET / HTTP/1.1\r\n$HOST${"X: y\r\n".repeat(101)}\r\n" to 431,
        )

        for ((text, status) in garbage) {
            val client = client()
            client.send(text)
            assertWithMessage(text.take(60)).that(client.response().status).isEqualTo(status)
            assertWithMessage(text.take(60)).that(client.isClosedByServer()).isTrue()
        }

        assertServerAnswers()
    }

    @Test
    fun `a body of 4 MB is taken`() = test {
        val dota = client()
        val start = """{"auth":{"token":"$TOKEN"},"x":""""
        val body = start + "a".repeat(4 * 1024 * 1024 - start.length - 2) + "\"}"

        dota.post(body)

        assertThat(dota.response().status).isEqualTo(200)
    }

    @Test
    fun `a client that stops halfway does not hold the others and is dropped by the timeout`() = test(readTimeout = 100.milliseconds) {
        val slow = client()
        slow.send("POST / HTTP/1.1\r\n${HOST}Content-Length: 100\r\n\r\n{")

        assertServerAnswers()
        assertThat(slow.isClosedByServer()).isTrue()
    }

    @Test
    fun `a client that leaves halfway does no harm`() = test {
        client().apply { send("POST / HTTP/1.1\r\n${HOST}Content-Length: 100\r\n\r\n{") }.close()
        client().apply { send("GET / HT") }.close()
        client().close()

        assertServerAnswers()
    }

    @Test
    fun `no more than 16 connections at once, a free place is taken again`() = test {
        val many = List(16) { client().apply { get("/status") } }
        many.forEach { assertThat(it.response().status).isEqualTo(200) }

        val extra = client()
        assertThat(extra.response().status).isEqualTo(503)
        assertThat(extra.isClosedByServer()).isTrue()

        many.first().send("GET /status HTTP/1.1\r\n${HOST}Connection: close\r\n\r\n")
        many.first().response()
        assertThat(many.first().isClosedByServer()).isTrue()
        assertServerAnswers()
    }

    @Test
    fun `the client is told to go on with a big body`() = test {
        val dota = client()
        val body = packet("big")
        dota.send("POST / HTTP/1.1\r\n${HOST}Expect: 100-continue\r\nContent-Length: ${body.length}\r\n\r\n")

        assertThat(dota.response().status).isEqualTo(100)
        dota.send(body)
        assertThat(dota.response().status).isEqualTo(200)
    }

    @Test
    fun `the connection is closed when the client asks and after HTTP 1_0`() = test {
        for (text in listOf("GET /status HTTP/1.1\r\n${HOST}Connection: Close\r\n\r\n", "GET /status HTTP/1.0\r\n$HOST\r\n")) {
            val client = client()
            client.send(text)
            assertThat(client.response().status).isEqualTo(200)
            assertThat(client.isClosedByServer()).isTrue()
        }
    }

    @Test
    fun `only an address in Host is served, a name may be a trick of another site`() = test {
        val hosts = mapOf(
            "192.168.1.15:3000" to 200,
            "192.168.1.15" to 200,
            "localhost:3000" to 200,
            "LOCALHOST" to 200,
            "[::1]:3000" to 200,
            "[fe80::1%25wlan0]" to 200,
            "evil.example" to 403,
            "evil.example:3000" to 403,
            "192.168.1.15.evil.example" to 403,
            "1.2.3.4.5" to 403,
            "999.1.1.1" to 403,
            "[evil.example]" to 403,
            "" to 403,
        )

        for ((host, status) in hosts) {
            val client = client()
            client.send("GET /status HTTP/1.1\r\nHost: $host\r\n\r\n")
            assertWithMessage(host).that(client.response().status).isEqualTo(status)
        }
    }

    @Test
    fun `the page in the language of the browser`() = test {
        val events = events()
        val browser = client()

        browser.send("GET / HTTP/1.1\r\n${HOST}Accept-Language: uk,en;q=0.5\r\n\r\n")
        val page = browser.response()

        assertThat(page.status).isEqualTo(200)
        assertThat(page.headers["content-type"]).isEqualTo("text/html; charset=utf-8")
        assertThat(page.body).contains("<html lang=\"ru\">")
        assertThat(events.next()).isEqualTo(Event.PageOpened)

        browser.get("/?from=somewhere")
        assertThat(browser.response().body).contains("<html lang=\"en\">")
    }

    @Test
    fun `the file has the address the browser came to`() = test {
        val events = events()
        val address = "127.0.0.1:${server.port.value}"
        val browser = client()

        browser.get("/gamestate_integration_aboutdota.cfg")
        val file = browser.response()

        assertThat(file.status).isEqualTo(200)
        assertThat(file.headers["content-disposition"]).isEqualTo("attachment; filename=\"gamestate_integration_aboutdota.cfg\"")
        assertThat(file.body).isEqualTo(gsiConfig("http://$address/", TOKEN))
        assertThat(events.next()).isEqualTo(Event.FileTaken(address))
    }

    @Test
    fun `the file is not given when nobody is connecting, packets are still taken`() = test {
        server.isFileGiven = false
        val browser = client()

        browser.get("/gamestate_integration_aboutdota.cfg")
        val file = browser.response()
        assertThat(file.status).isEqualTo(403)
        assertThat(file.body).isEmpty()

        browser.post(packet("first"))
        assertThat(browser.response().status).isEqualTo(200)
    }

    @Test
    fun `fonts and pictures are there, the rest is not found`() = test {
        val browser = client()
        val paths = mapOf(
            "/legion_commander.webp" to 200,
            "/alegreya_sans_bold.woff2" to 200,
            "/favicon.ico" to 404,
            "/page.html" to 404,
            "/../server/GsiServer.class" to 404,
            "//etc/passwd" to 404,
            "/%2e%2e/" to 404,
        )

        for ((path, status) in paths) {
            browser.get(path)
            assertWithMessage(path).that(browser.response().status).isEqualTo(status)
        }
    }

    @Test
    fun `the status goes from the page to the first packet`() = test {
        val browser = client()
        val dota = client()
        assertThat(browser.status()).isEqualTo("""{"step":"page","isHelpNeeded":false,"isFileOld":false}""")

        browser.get("/")
        browser.response()
        assertThat(browser.status()).isEqualTo("""{"step":"file","isHelpNeeded":false,"isFileOld":false}""")

        browser.get("/gamestate_integration_aboutdota.cfg")
        browser.response()
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":false,"isFileOld":false}""")

        dota.post("""{"auth":{"token":"wrong"}}""")
        dota.response()
        time += 89.seconds
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":false,"isFileOld":false}""")
        time += 1.seconds
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":true,"isFileOld":false}""")

        dota.post(packet("first"))
        dota.response()
        assertThat(browser.status()).isEqualTo("""{"step":"done","isHelpNeeded":false,"isFileOld":false}""")
    }

    @Test
    fun `Dota was closed after it worked - the page waits again, without the help`() = test {
        val browser = client()
        val dota = client()
        browser.get("/gamestate_integration_aboutdota.cfg")
        browser.response()
        time += 5.seconds
        dota.post(packet("first"))
        dota.response()

        time += 59.seconds
        assertThat(browser.status()).isEqualTo("""{"step":"done","isHelpNeeded":false,"isFileOld":false}""")
        time += 60.seconds
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":false,"isFileOld":false}""")
    }

    // the browser holds the new file back, the player does not see it and starts Dota with the one of another phone
    @Test
    fun `Dota with an old file is told from a silent one`() = test {
        val events = events()
        val browser = client()
        val dota = client()
        browser.get("/gamestate_integration_aboutdota.cfg")
        browser.response()
        events.next()

        for (old in listOf("""{"provider":{"name":"Dota 2"},"auth":{"token":"old"}}""", """{"provider":{"name":"Dota 2"}}""")) {
            dota.post(old)
            assertThat(dota.response().status).isEqualTo(401)
            assertThat(events.next()).isEqualTo(Event.OldFile)
        }
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":false,"isFileOld":true}""")

        dota.post(packet("by the new file"))
        dota.response()
        assertThat(browser.status()).isEqualTo("""{"step":"done","isHelpNeeded":false,"isFileOld":false}""")
    }

    @Test
    fun `a closed Dota with an old file is forgotten, taking the file again starts over`() = test {
        val browser = client()
        val dota = client()
        dota.post("""{"provider":{"name":"Dota 2"}}""")
        dota.response()
        time += 60.seconds
        assertThat(browser.status()).isEqualTo("""{"step":"page","isHelpNeeded":false,"isFileOld":false}""")

        dota.post("""{"provider":{"name":"Dota 2"}}""")
        dota.response()
        browser.get("/gamestate_integration_aboutdota.cfg")
        browser.response()
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":false,"isFileOld":false}""")
    }

    @Test
    fun `a new file is waited for like the first one`() = test {
        val browser = client()
        val dota = client()
        dota.post(packet("by the old file"))
        dota.response()

        browser.get("/gamestate_integration_aboutdota.cfg")
        browser.response()
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":false,"isFileOld":false}""")
        time += 90.seconds
        assertThat(browser.status()).isEqualTo("""{"step":"dota","isHelpNeeded":true,"isFileOld":false}""")
    }

    @Test
    fun `a busy port is stepped over`() = runBlocking {
        ServerSocket(0).use { busy ->
            server = server()
            server.start(busy.localPort)

            assertThat(server.awaitPort() - busy.localPort).isIn(1..5)
            assertServerAnswers()
        }
    }

    @Test
    fun `all ports are busy - a failure, and a new start can work`() = runBlocking {
        var isBusy = true
        server = server(bind = { if (isBusy) throw IOException("busy") else ServerSocket(0) })
        server.start()
        withTimeout(5.seconds) { server.isFailed.first { it } }
        assertThat(server.port.value).isNull()

        isBusy = false
        server.start()
        server.awaitPort()

        assertThat(server.isFailed.value).isFalse()
        assertServerAnswers()
    }

    @Test
    fun `the system took the socket away - the server listens again`() = runBlocking {
        val first = ServerSocket(0)
        val sockets = ArrayDeque(listOf(first, ServerSocket(0)))
        server = server(bind = { sockets.removeFirst() })
        server.start()
        server.awaitPort()

        first.close()
        withTimeout(5.seconds) { server.port.filterNotNull().first { it != first.localPort } }

        assertServerAnswers()
    }

    @Test
    fun `stop closes every connection, start serves again and remembers what was done`() = test {
        val browser = client()
        browser.get("/")
        browser.response()
        val port = server.awaitPort()

        server.stop()

        assertThat(server.port.value).isNull()
        assertThat(browser.isClosedByServer()).isTrue()
        server.stop()

        server.start(port)
        server.start(port)
        assertThat(client().status()).contains("file")
    }

    @Test
    fun `stop right after start leaves nothing open`() = runBlocking {
        val bound = mutableListOf<ServerSocket>()
        server = server(bind = { ServerSocket(0).also { socket -> synchronized(bound) { bound += socket } } })

        repeat(20) {
            server.start()
            server.stop()
        }
        server.start()
        val port = server.awaitPort()

        withTimeout(5.seconds) { while (synchronized(bound) { bound.any { !it.isClosed && it.localPort != port } }) yield() }
        assertServerAnswers()
    }

    @Test
    fun `start right after stop waits for its port, Dota knows only that one`() = runBlocking {
        val asked = mutableListOf<Int>()
        var isHeld = false
        // on the iPhone the port is free only when the thread that waits for clients has left
        server = server(bind = { port ->
            synchronized(asked) { asked += port }
            if (isHeld) throw IOException("busy")
            isHeld = true
            object : ServerSocket(0) {
                override fun accept(): Socket = try {
                    super.accept()
                } catch (e: IOException) {
                    Thread.sleep(200)
                    isHeld = false
                    throw e
                }
            }
        })
        server.start(3000)
        server.awaitPort()

        // the second one is stopped before it begins, the third still waits for the first
        repeat(2) {
            server.stop()
            server.start(3000)
        }
        server.awaitPort()

        assertThat(asked).containsExactly(3000, 3000)
        assertServerAnswers()
    }

    @Test
    fun `the end of the scope closes the sockets`() = test {
        val browser = client()
        browser.status()

        scope.cancel()

        assertThat(browser.isClosedByServer()).isTrue()
        assertThat(server.port.first { it == null }).isNull()
    }

    private fun test(readTimeout: Duration = 60.seconds, body: suspend () -> Unit): Unit = runBlocking {
        server = server(readTimeout)
        server.start(0)
        server.awaitPort()
        body()
    }

    private fun server(readTimeout: Duration = 60.seconds, bind: (Int) -> ServerSocket = ::ServerSocket) =
        GsiServer(scope, Dispatchers.IO, TOKEN, time, readTimeout) { port -> JvmListener(bind(port)) }.apply { isFileGiven = true }

    private suspend fun GsiServer.awaitPort(): Int = withTimeout(5.seconds) { port.filterNotNull().first() }

    private suspend fun assertServerAnswers() = assertThat(client().status()).contains("step")

    private suspend fun client() = RawClient(server.awaitPort()).also(clients::add)

    private fun events(): ReceiveChannel<Event> = server.events.produceIn(scope)

    private suspend fun ReceiveChannel<Event>.next(): Event = withTimeout(5.seconds) { receive() }

    private fun packet(name: String) = """{"map":{"name":"start"},"player":{"name":"$name"},"auth":{"token":"$TOKEN"}}"""

    private companion object {
        const val TOKEN = "5f0c2d"
    }
}

private const val HOST = "Host: 127.0.0.1\r\n"

private fun postText(body: String) = "POST / HTTP/1.1\r\n${HOST}Content-Type: application/json\r\nContent-Length: ${body.toByteArray().size}\r\n\r\n$body"

/** Speaks HTTP by hand, as a browser, Dota or somebody rude. */
private class RawClient(port: Int) {

    class Response(val status: Int, val headers: Map<String, String>, val body: String)

    private val socket = Socket(InetAddress.getLoopbackAddress(), port).apply { soTimeout = 5_000 }
    private val input = socket.getInputStream().buffered()

    fun send(text: String) = try {
        socket.getOutputStream().write(text.toByteArray())
    } catch (_: IOException) {
        // the server may say no before it has read everything
    }

    fun get(path: String) = send("GET $path HTTP/1.1\r\n$HOST\r\n")

    fun post(body: String) = send(postText(body))

    fun status(): String {
        get("/status")
        return response().body
    }

    fun response(): Response {
        val status = line().split(" ")[1].toInt()
        val headers = generateSequence { line().ifEmpty { null } }.associate { it.substringBefore(": ").lowercase() to it.substringAfter(": ") }
        val body = ByteArray(headers["content-length"]?.toInt() ?: 0)
        var read = 0
        while (read < body.size) read += input.read(body, read, body.size - read).also { check(it > 0) }
        return Response(status, headers, body.decodeToString())
    }

    fun isClosedByServer(): Boolean = try {
        input.read() == -1
    } catch (e: IOException) {
        e !is SocketTimeoutException
    }

    fun close() = socket.close()

    private fun line(): String = buildString {
        while (true) {
            val char = input.read()
            check(char >= 0) { "closed by the server after '$this'" }
            if (char == '\n'.code) break
            append(char.toChar())
        }
    }.removeSuffix("\r")
}
