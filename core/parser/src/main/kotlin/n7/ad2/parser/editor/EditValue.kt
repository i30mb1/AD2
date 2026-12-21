package n7.ad2.parser.editor

import n7.ad2.parser.heroes.valve.ValveHeroParser.cleanText
import org.json.simple.JSONArray
import org.json.simple.JSONObject

/** Brings what came from the browser to the form the parser writes. Anything else is an [IllegalArgumentException]. */
internal object EditValue {

    private const val MAX_TEXT = 10_000
    private const val MAX_ITEMS = 200
    private val sectionLevels = 2L..4L
    private val fontTag = Regex("""<font\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val fontColor = Regex("""<font color=(['"])#[0-9a-fA-F]{6}\1>""")

    /** [hasIcon] tells if the app has the picture. Null means the block is empty. */
    fun normalize(kind: EditKind, value: Any?, hasIcon: (String) -> Boolean): Any? = when (kind) {
        EditKind.TEXT -> text(value)
        EditKind.LINES -> lines(value)
        EditKind.PLAYSTYLE -> playstyle(value)
        EditKind.SECTIONS -> sections(value, hasIcon).takeIf { it.isNotEmpty() }
        EditKind.NOTES -> notes(value).takeIf { it.isNotEmpty() }
    }

    private fun text(value: Any?): String {
        val text = value as? String ?: throw IllegalArgumentException("ожидался текст")
        require(text.length <= MAX_TEXT) { "текст длиннее $MAX_TEXT знаков" }
        return text.filter { it >= ' ' || it == '\n' || it == '\t' }
            .cleanText()
            .replace(fontTag) { tag -> tag.value.takeIf(fontColor::matches).orEmpty() }
    }

    private fun lines(value: Any?): JSONArray = list(value).map(::text).filter { it.isNotEmpty() }.toJsonArray()

    private fun playstyle(value: Any?): JSONObject? {
        val source = value as? JSONObject ?: return null
        val playstyle = JSONObject().apply {
            put("text", text(source["text"] ?: ""))
            put("pros", lines(source["pros"]))
            put("cons", lines(source["cons"]))
        }
        return playstyle.takeIf { it.values.any { part -> part != "" && part != JSONArray() } }
    }

    private fun sections(value: Any?, hasIcon: (String) -> Boolean): JSONArray = list(value).map { item ->
        val section = item as? JSONObject ?: throw IllegalArgumentException("ожидался раздел")
        val entries = list(section["entries"]).map { entry(it, hasIcon) }.filter { it["name"] != null || (it["lines"] as JSONArray).isNotEmpty() }
        JSONObject().apply {
            put("title", text(section["title"] ?: "").ifEmpty { throw IllegalArgumentException("у раздела нет названия") })
            put("level", (section["level"] as? Long)?.takeIf { it in sectionLevels } ?: throw IllegalArgumentException("неверный уровень раздела"))
            put("entries", entries.toJsonArray())
        }
    }.let { all ->
        // a heading without own lines stays while its parts follow: "Bad against" → "Items"
        all.filterIndexed { index, section ->
            val next = all.getOrNull(index + 1)
            (section["entries"] as JSONArray).isNotEmpty() || (next != null && (next["level"] as Long) > (section["level"] as Long))
        }
    }.toJsonArray()

    private fun entry(value: Any?, hasIcon: (String) -> Boolean): JSONObject {
        val entry = value as? JSONObject ?: throw IllegalArgumentException("ожидалась запись")
        val icon = entry["icon"] as? String
        require(icon == null || hasIcon(icon)) { "в приложении нет картинки $icon" }
        return JSONObject().apply {
            put("name", (entry["name"] as? String)?.let(::text)?.takeIf { it.isNotEmpty() })
            put("icon", icon)
            put("lines", lines(entry["lines"]))
        }
    }

    private fun notes(value: Any?): JSONArray = list(value).mapNotNull { item ->
        val note = item as? JSONObject ?: throw IllegalArgumentException("ожидалась заметка")
        val text = text(note["text"] ?: "").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        JSONObject().apply {
            put("text", text)
            put("tag", (note["tag"] as? String)?.let(::text)?.takeIf { it.isNotEmpty() })
            put("indent", (note["indent"] as? Long)?.coerceIn(0, 3) ?: 0L)
        }
    }.toJsonArray()

    private fun list(value: Any?): List<Any?> = when (value) {
        null -> emptyList()
        is JSONArray -> value.also { require(it.size <= MAX_ITEMS) { "больше $MAX_ITEMS строк" } }
        else -> throw IllegalArgumentException("ожидался список")
    }

    private fun List<Any?>.toJsonArray(): JSONArray = JSONArray().also { it.addAll(this) }
}
