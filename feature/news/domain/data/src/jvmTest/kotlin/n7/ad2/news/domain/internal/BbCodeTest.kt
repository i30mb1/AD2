package n7.ad2.news.domain.internal

import org.junit.Assert.assertEquals
import org.junit.Test

class BbCodeTest {

    @Test
    fun `new lines around the tags of blocks are only formatting`() {
        assertEquals("<h2>Heroes</h2><p>Axe<br>Lina</p>", bbCodeToHtml("[h2]Heroes[/h2]\r\n\r\n[p]Axe\nLina[/p]\n"))
    }

    @Test
    fun `a link keeps its address with quotes and without`() {
        assertEquals("""<a href="https://dota2.com">here</a>""", bbCodeToHtml("""[url="https://dota2.com"]here[/url]"""))
        assertEquals("""<a href="https://dota2.com">here</a>""", bbCodeToHtml("[url=https://dota2.com]here[/url]"))
    }

    @Test
    fun `a link without an address leads to its text`() {
        assertEquals("""<a href="https://dota2.com">https://dota2.com</a>""", bbCodeToHtml("[url]https://dota2.com[/url]"))
    }

    @Test
    fun `the text of a link may have a few lines and tags`() {
        assertEquals("""<a href="https://dota2.com">Patch<br><b>7.42</b></a>""", bbCodeToHtml("[url=https://dota2.com]Patch\n[b]7.42[/b][/url]"))
    }

    @Test
    fun `both kinds of pictures become the same tag`() {
        assertEquals("""<img src="https://a/b.png"/>""", bbCodeToHtml("[img] https://a/b.png [/img]"))
        assertEquals("""<img src="https://a/b.png"/>""", bbCodeToHtml("""[img src="https://a/b.png" width=5][/img]"""))
    }

    @Test
    fun `items of a list and capital letters are understood`() {
        assertEquals("<ul><li>Fixed Bane<li>Fixed Lina</ul>", bbCodeToHtml("[LIST]\n[*]Fixed Bane\n[*]Fixed Lina\n[/LIST]"))
    }

    @Test
    fun `tags the app can not show leave only their text`() {
        assertEquals("Hidden", bbCodeToHtml("[expand type=details]Hidden[/expand][previewyoutube=abc;full][/previewyoutube]"))
    }

    @Test
    fun `the token of Steam becomes the address of a picture`() {
        val post = SteamPost(contents = "[img]{STEAM_CLAN_LOC_IMAGE}/1/a.png[/img]", feedType = 1)
        assertEquals("""<img src="$STEAM_CLAN_IMAGE/1/a.png"/>""", post.html())
    }

    @Test
    fun `a post of the press is html already`() {
        assertEquals("<p>[b]Axe[/b]\n</p>", SteamPost(contents = "<p>[b]Axe[/b]\n</p>").html())
    }
}
