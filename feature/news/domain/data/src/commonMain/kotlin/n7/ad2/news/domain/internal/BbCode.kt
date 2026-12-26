package n7.ad2.news.domain.internal

/** The newer posts have the second one, LOC is for a picture in the language of the reader. */
internal val CLAN_IMAGE_TOKEN = Regex("""\{STEAM_CLAN_(?:LOC_)?IMAGE\}""")

/** The body of the post as html, whatever Steam gave it in. */
internal fun SteamPost.html(): String {
    val text = contents.replace(CLAN_IMAGE_TOKEN, STEAM_CLAN_IMAGE)
    return if (isOfficial) bbCodeToHtml(text) else text
}

internal fun bbCodeToHtml(bbCode: String): String {
    var text = bbCode.replace("\r", "")
    // new lines next to block tags are only formatting, the rest are real line breaks
    text = BLOCK_NEWLINES.replace(text) { it.groupValues[1] }
    text = text.replace("\n", "<br>")
    text = IMG_WITH_SRC.replace(text) { """<img src="${it.groupValues[1]}"/>""" }
    text = IMG_WITH_BODY.replace(text) { """<img src="${it.groupValues[1].trim()}"/>""" }
    // links stay links, the screen opens them in the browser
    text = URL_TAG.replace(text) { match ->
        val href = match.groupValues[1].trim().trim('"').ifEmpty { match.groupValues[2] }
        """<a href="$href">${match.groupValues[2]}</a>"""
    }
    text = EMPTY_TAG.replace(text, "")
    for ((bb, html) in SIMPLE_TAGS) {
        text = text.replace("[$bb]", "<$html>", ignoreCase = true)
        text = text.replace("[/$bb]", "</$html>", ignoreCase = true)
    }
    text = text.replace("[*]", "<li>")
    return UNKNOWN_TAG.replace(text, "")
}

// Android's ICU regex is stricter than java.util: every ] and } is escaped
private val BLOCK_NEWLINES = Regex("""\n*(\[/?(?:p|h[1-6]|list|olist|table|tr|td|th|expand[^\]]*)\]|\[\*\])\n*""", RegexOption.IGNORE_CASE)
private val IMG_WITH_SRC = Regex("""\[img src="([^"]+)"[^\]]*\]\s*\[/img\]""", RegexOption.IGNORE_CASE)
private val IMG_WITH_BODY = Regex("""\[img[^\]]*\](.*?)\[/img\]""", RegexOption.IGNORE_CASE)
// the iPhone has no option for a dot that takes new lines
private val URL_TAG = Regex("""\[url(?:=([^\]]*))?\]([\s\S]*?)\[/url\]""", RegexOption.IGNORE_CASE)
private val EMPTY_TAG = Regex("""\[previewyoutube[^\]]*\]\[/previewyoutube\]""", RegexOption.IGNORE_CASE)
private val UNKNOWN_TAG = Regex("""\[/?(?:expand|previewyoutube|o|spoiler|noparse)[^\]]*\]""", RegexOption.IGNORE_CASE)
private val SIMPLE_TAGS = mapOf(
    "p" to "p", "h1" to "h1", "h2" to "h2", "h3" to "h3", "h4" to "h4", "h5" to "h5",
    "b" to "b", "i" to "i", "u" to "u", "strike" to "s", "quote" to "blockquote", "code" to "pre",
    "list" to "ul", "olist" to "ol", "table" to "table", "tr" to "tr", "td" to "td", "th" to "th",
)
