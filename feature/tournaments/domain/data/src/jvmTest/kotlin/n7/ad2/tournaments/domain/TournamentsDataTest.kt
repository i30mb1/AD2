package n7.ad2.tournaments.domain

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TournamentsDataTest {

    private fun item(id: Int, time: String) = """<div class="list-match-item"><a class="cybersport-matches__matches-match-wrap" href="/match/$id">
        <div class="cybersport-matches__matches-block-left"></div><div class="cybersport-matches__matches-time">$time</div><div class="cybersport-matches__matches-block-right"></div></a></div>"""

    @Test
    fun `only the matches that are on are counted for the menu`() = runBlocking {
        val asked = mutableListOf<String>()
        val data = TournamentsData({ url -> asked += url; item(1, "<div class=live></div>") + item(2, "<div class=live></div>") + item(3, "") }, Dispatchers.Default)

        assertEquals(2, data.countLiveMatches())
        assertEquals(listOf("https://dota2.ru/esport/matches/"), asked)
    }

    /** The menu shows nothing then, it is not a failure. */
    @Test
    fun `a page without matches has none that are on`() = runBlocking {
        assertEquals(0, TournamentsData({ "" }, Dispatchers.Default).countLiveMatches())
    }

    @Test
    fun `a page is asked for as a computer does, wherever it has moved to`() = withServer { address ->
        assertEquals("Матч ${TournamentsData.USER_AGENT}", httpGet("$address/old"))
    }

    @Test
    fun `a page that is not there is a failure with its number`() = withServer { address ->
        val error = assertThrows(IOException::class.java) { httpGet("$address/none") }
        assertEquals("HTTP error fetching URL. Status=404, URL=[$address/none]", error.message)
    }

    private fun withServer(check: (address: String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { request ->
            when (request.requestURI.path) {
                "/old" -> {
                    request.responseHeaders["Location"] = "/new"
                    request.sendResponseHeaders(302, -1)
                }
                "/new" -> {
                    val page = "Матч ${request.requestHeaders.getFirst("User-Agent")}".toByteArray()
                    request.sendResponseHeaders(200, page.size.toLong())
                    request.responseBody.write(page)
                }
                else -> request.sendResponseHeaders(404, -1)
            }
            request.close()
        }
        server.start()
        try {
            check("http://${server.address.address.hostAddress}:${server.address.port}")
        } finally {
            server.stop(0)
        }
    }
}
