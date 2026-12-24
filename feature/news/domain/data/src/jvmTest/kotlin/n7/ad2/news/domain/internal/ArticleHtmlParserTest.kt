package n7.ad2.news.domain.internal

import n7.ad2.items.domain.model.ArticleBlock
import n7.ad2.items.domain.model.ArticleText
import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleHtmlParserTest {

    @Test
    fun `paragraphs keep bold text and links`() {
        val blocks = ArticleHtmlParser.parse("""<p>Patch is out, notes <a href="https://www.dota2.com/patches/7.41f">here</a>. <b>Enjoy</b></p>""")
        assertEquals(
            listOf(
                ArticleBlock.Paragraph(
                    listOf(
                        ArticleText("Patch is out, notes "),
                        ArticleText("here", link = "https://www.dota2.com/patches/7.41f"),
                        ArticleText(". "),
                        ArticleText("Enjoy", isBold = true),
                    ),
                ),
            ),
            blocks,
        )
    }

    @Test
    fun `list items become separate blocks after the text before the list`() {
        val blocks = ArticleHtmlParser.parse("In addition:<br><ul><li>Fixed Bane</li><li>Fixed <i>Lina</i></li></ul>")
        assertEquals(
            listOf(
                ArticleBlock.Paragraph(listOf(ArticleText("In addition:"))),
                ArticleBlock.ListItem(listOf(ArticleText("Fixed Bane"))),
                ArticleBlock.ListItem(listOf(ArticleText("Fixed "), ArticleText("Lina", isItalic = true))),
            ),
            blocks,
        )
    }

    @Test
    fun `nested list goes after its parent item`() {
        val blocks = ArticleHtmlParser.parse("<ul><li>Heroes<ul><li>Axe</li></ul></li></ul>")
        assertEquals(
            listOf(
                ArticleBlock.ListItem(listOf(ArticleText("Heroes"))),
                ArticleBlock.ListItem(listOf(ArticleText("Axe"))),
            ),
            blocks,
        )
    }

    @Test
    fun `images split the text and iframes are dropped`() {
        val blocks = ArticleHtmlParser.parse("""Before<img src="https://cdn/a.png"/>After<iframe src="https://youtube"></iframe>""")
        assertEquals(
            listOf(
                ArticleBlock.Paragraph(listOf(ArticleText("Before"))),
                ArticleBlock.Image("https://cdn/a.png"),
                ArticleBlock.Paragraph(listOf(ArticleText("After"))),
            ),
            blocks,
        )
    }

    @Test
    fun `headings are bold and blank paragraphs disappear`() {
        val blocks = ArticleHtmlParser.parse("<h2>Changes</h2><p>   </p><br><br>")
        assertEquals(listOf(ArticleBlock.Heading(listOf(ArticleText("Changes", isBold = true)))), blocks)
    }

    @Test
    fun `line breaks inside a paragraph are kept without extra spaces`() {
        val blocks = ArticleHtmlParser.parse("<p>First line <br> second line</p>")
        assertEquals(listOf(ArticleBlock.Paragraph(listOf(ArticleText("First line\nsecond line")))), blocks)
    }

    @Test
    fun `the rows of a table are lines of text`() {
        val blocks = ArticleHtmlParser.parse("<table><tr><th>Tier</th><th>Rewards</th></tr><tr><td>Silver</td><td> <b>Spray</b> &amp; emoticon</td></tr><tr><td></td></tr></table>")
        assertEquals(
            listOf(
                ArticleBlock.Paragraph(listOf(ArticleText("Tier · Rewards"))),
                ArticleBlock.Paragraph(listOf(ArticleText("Silver · Spray & emoticon"))),
            ),
            blocks,
        )
    }

    @Test
    fun `a quote is in italics and a preformatted text is a paragraph`() {
        val blocks = ArticleHtmlParser.parse("<blockquote>Gaben</blockquote><pre>bind  key</pre>")
        assertEquals(
            listOf(
                ArticleBlock.Quote(listOf(ArticleText("Gaben", isItalic = true))),
                ArticleBlock.Paragraph(listOf(ArticleText("bind key"))),
            ),
            blocks,
        )
    }

    @Test
    fun `broken html and unknown tags keep the text`() {
        val blocks = ArticleHtmlParser.parse("""<p>One<p>Two <hero>Axe</hero> &#8212; <a href="/local">link</a><ul><li>First<li>Second""")
        assertEquals(
            listOf(
                ArticleBlock.Paragraph(listOf(ArticleText("One"))),
                ArticleBlock.Paragraph(listOf(ArticleText("Two Axe \u2014 link"))),
                ArticleBlock.ListItem(listOf(ArticleText("First"))),
                ArticleBlock.ListItem(listOf(ArticleText("Second"))),
            ),
            blocks,
        )
    }

    @Test
    fun `a picture without an address in the internet is dropped`() {
        assertEquals(emptyList<ArticleBlock>(), ArticleHtmlParser.parse("""<img src="data:image/png;base64,AAAA"><img><script>var a = "text"</script>"""))
    }

    @Test
    fun `an empty text has no blocks`() {
        assertEquals(emptyList<ArticleBlock>(), ArticleHtmlParser.parse(""))
    }
}
