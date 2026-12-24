package n7.ad2.news.domain

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.runBlocking
import n7.ad2.items.domain.model.ArticleBlock
import n7.ad2.items.domain.model.ArticleText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsDataTest {

    private val asked = mutableListOf<String>()
    private val logs = mutableListOf<String>()
    private var answer: () -> String = { error("nobody asked for it") }
    private val data = NewsData(
        httpGet = { url ->
            asked += url
            answer()
        },
        io = Dispatchers.Unconfined,
        log = { logs += it },
    )

    private fun posts(vararg posts: String): () -> String = { """{"appnews":{"appid":570,"newsitems":[${posts.joinToString(",")}]}}""" }
    private fun titles(count: Int) = Array(count) { """{"title":"Post $it"}""" }

    @Test
    fun `a page is what is left after the posts of the pages before it`() = runBlocking {
        answer = posts(*titles(20))
        assertEquals((0..14).map { "Post $it" }, data.getNews(1).single().map { it.title })
        assertEquals((15..19).map { "Post $it" }, data.getNews(2).single().map { it.title })
        assertEquals(listOf(2, 2, 2, 2, 2), data.loadPage(2).map { it.loadedFromPage })
        assertEquals("https://api.steampowered.com/ISteamNews/GetNewsForApp/v2/?appid=570&count=15", asked.first())
        assertEquals("https://api.steampowered.com/ISteamNews/GetNewsForApp/v2/?appid=570&count=30", asked.last())
    }

    @Test
    fun `an announcement of Valve is told from the press`() = runBlocking {
        answer = posts(
            """{"title":"7.42","url":"https://steam/1","author":"flynnch","contents":"[img]{STEAM_CLAN_IMAGE}/1/a.png[/img]","feedlabel":"Community Announcements","date":1796687563,"feed_type":1}""",
            """{"title":"Патч","url":"https://steam/2","contents":"<img src=\"https://a/b.JPG?w=1\"/>","feedlabel":"PlayGround.ru - Компьютерные игры","feedname":"pg","feed_type":0}""",
            """{"title":"Trove","contents":"no pictures","feedlabel":"","feedname":"rps","feed_type":0}""",
        )
        val (valve, press, nameless) = data.loadPage(1)
        assertTrue(valve.isOfficial)
        assertEquals("Valve", valve.source)
        assertEquals("flynnch", valve.author)
        assertEquals(1_796_687_563, valve.date)
        assertEquals("https://steam/1", valve.articleUrl)
        assertEquals("https://clan.cloudflare.steamstatic.com/images/1/a.png", valve.urlImage)
        assertFalse(press.isOfficial)
        assertEquals("PlayGround.ru", press.source)
        assertEquals("https://a/b.JPG", press.urlImage)
        assertEquals("rps", nameless.source)
        assertEquals("https://cdn.cloudflare.steamstatic.com/steam/apps/570/header.jpg", nameless.urlImage)
    }

    @Test
    fun `without the internet the menu gets an empty page and a list without a database gets the reason`() {
        answer = { throw IOException("no internet") }
        runBlocking { assertTrue(data.getNews(1).single().isEmpty()) }
        assertEquals(listOf("could not load news page 1: no internet"), logs)
        assertThrows(IOException::class.java) { runBlocking { data.loadPage(1) } }
    }

    @Test
    fun `an article is found by its address`() = runBlocking {
        answer = posts(
            """{"url":"https://steam/1","contents":"[p]Not this one[/p]","feed_type":1}""",
            """{"url":"https://steam/2","contents":"[p]This [b]one[/b][/p]","feed_type":1}""",
        )
        val article = data.getArticle("https://steam/2").single()
        assertEquals(listOf(ArticleBlock.Paragraph(listOf(ArticleText("This "), ArticleText("one", isBold = true)))), article.blocks)
        assertEquals("https://api.steampowered.com/ISteamNews/GetNewsForApp/v2/?appid=570&count=300&maxlength=0", asked.single())
    }

    @Test
    fun `an article of a list without a database is there without the internet`() = runBlocking {
        answer = posts("""{"url":"https://steam/1","contents":"[p]Patch[/p]","feed_type":1}""")
        data.loadPage(1)
        answer = { throw IOException("no internet") }
        assertEquals(listOf(ArticleBlock.Paragraph(listOf(ArticleText("Patch")))), data.getArticle("https://steam/1").single().blocks)
        assertThrows(IOException::class.java) { runBlocking { data.getArticle("https://steam/2").single() } }
        Unit
    }

    @Test
    fun `an article that has left the feed is an error`() {
        answer = posts("""{"url":"https://steam/1"}""")
        assertThrows(IllegalStateException::class.java) { runBlocking { data.getArticle("https://steam/2").single() } }
    }
}
