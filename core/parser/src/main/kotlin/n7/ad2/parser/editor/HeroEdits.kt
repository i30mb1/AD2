package n7.ad2.parser.editor

import org.json.simple.JSONArray
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser

/** [value] is what a person wrote, [source] is the text of the parser it replaced. */
internal data class Edit(val value: Any?, val source: Any?)

internal enum class EditKind { TEXT, LINES, PLAYSTYLE, SECTIONS, NOTES }

/**
 * A place of `description.json` a person can edit. [isGame] texts come from Valve with the numbers of the current
 * patch, the others from the community wiki.
 */
internal data class EditField(val path: String, val kind: EditKind, val isGame: Boolean)

/**
 * Edits lie over the `description.json` of the parser, so a new patch brings new numbers and keeps the texts people
 * wrote. The app reads the paths of applied edits from [VERIFIED].
 *
 * Paths: `short`, `bio`, `trivia`, `guide`, `tips`, `items`, `counters`,
 * `ability/<key>/<description|notes|scepter|shard|wikiNotes>`, `talent/<level>/<left|right>`.
 */
internal object HeroEdits {

    const val VERIFIED = "verified"

    /** [stale] are edits left out: the game changed the text under them or has no such ability any more. */
    class Result(val description: JSONObject, val stale: Set<String>)

    fun fields(description: JSONObject): List<EditField> = buildList {
        add(EditField("guide", EditKind.PLAYSTYLE, isGame = false))
        add(EditField("items", EditKind.SECTIONS, isGame = false))
        add(EditField("counters", EditKind.SECTIONS, isGame = false))
        add(EditField("tips", EditKind.SECTIONS, isGame = false))
        add(EditField("short", EditKind.TEXT, isGame = true))
        add(EditField("bio", EditKind.TEXT, isGame = true))
        add(EditField("trivia", EditKind.LINES, isGame = false))
        description.objects("abilities").forEach { ability ->
            val path = "ability/${ability["key"]}"
            add(EditField("$path/description", EditKind.TEXT, isGame = true))
            add(EditField("$path/notes", EditKind.LINES, isGame = true))
            listOf("scepter", "shard").filter { ability[it] != null }.forEach { add(EditField("$path/$it", EditKind.TEXT, isGame = true)) }
            add(EditField("$path/wikiNotes", EditKind.NOTES, isGame = false))
        }
        description.objects("talents").forEach { talent ->
            listOf("left", "right").forEach { side -> add(EditField("talent/${talent["level"]}/$side", EditKind.TEXT, isGame = true)) }
        }
    }

    fun read(description: JSONObject, path: String): Any? = slot(description, path)?.let { (holder, key) -> holder[key] }

    /** False when the hero has no such place. An empty wiki block is removed, the app does not show it. */
    @Suppress("UNCHECKED_CAST")
    fun write(description: JSONObject, path: String, value: Any?): Boolean {
        if (path in guideParts && value != null) {
            val wiki = description.getOrPut("wiki") { JSONObject() } as JSONObject
            wiki.getOrPut("guide") { JSONObject() }
        }
        val (holder, key) = slot(description, path) ?: return path in guideParts
        val isOptional = path in wikiParts || path in guideParts || path.endsWith("/wikiNotes")
        if (isOptional && (value == null || (value as? JSONArray)?.isEmpty() == true)) {
            holder.remove(key)
            if (path in guideParts && holder.isEmpty()) (description["wiki"] as JSONObject).remove("guide")
        } else {
            (holder as MutableMap<Any?, Any?>)[key] = value
        }
        return true
    }

    fun apply(source: JSONObject, edits: Map<String, Edit>): Result {
        val description = source.copy()
        val fields = fields(source).associateBy { it.path }
        val stale = edits.filterTo(linkedMapOf()) { (path, edit) ->
            val field = fields[path] ?: return@filterTo true
            field.isGame && !same(read(source, path), edit.source)
        }.keys
        val applied = (edits.keys - stale).sorted()
        applied.forEach { path -> write(description, path, edits.getValue(path).value) }
        if (applied.isNotEmpty()) description.put(VERIFIED, JSONArray().apply { addAll(applied) })
        return Result(description, stale)
    }

    /** The `description.json` the parser wrote before [edits] were applied to it. */
    fun revert(description: JSONObject, edits: Map<String, Edit>): JSONObject {
        val source = description.copy()
        val verified = (source.remove(VERIFIED) as? JSONArray).orEmpty()
        verified.forEach { path -> edits[path]?.let { edit -> write(source, path as String, edit.source) } }
        return source
    }

    /** A key without a value and no key mean the same. */
    fun same(first: Any?, second: Any?): Boolean = withoutNulls(first) == withoutNulls(second)

    private fun withoutNulls(value: Any?): Any? = when (value) {
        is Map<*, *> -> value.filterValues { it != null }.mapValues { withoutNulls(it.value) }
        is List<*> -> value.map(::withoutNulls)
        else -> value
    }

    private val guideParts = mapOf("guide" to "playstyle", "tips" to "tips")
    private val wikiParts = mapOf("items" to "recommendedItems", "counters" to "counters")
    private val heroParts = setOf("short", "bio", "trivia")

    /** The object holding the value and its key there. */
    private fun slot(description: JSONObject, path: String): Pair<JSONObject, String>? {
        val parts = path.split("/")
        val wiki = description["wiki"] as? JSONObject
        return when {
            path in heroParts -> description to path
            path in wikiParts -> wiki?.let { it to wikiParts.getValue(path) }
            path in guideParts -> (wiki?.get("guide") as? JSONObject)?.let { it to guideParts.getValue(path) }
            parts.size == 3 && parts[0] == "ability" -> description.objects("abilities").firstOrNull { it["key"] == parts[1] }?.let { it to parts[2] }
            parts.size == 3 && parts[0] == "talent" -> description.objects("talents").firstOrNull { it["level"].toString() == parts[1] }?.let { it to parts[2] }
            else -> null
        }
    }
}

@Suppress("UNCHECKED_CAST")
internal fun JSONObject.byName(): Map<String, Any?> = this as Map<String, Any?>

internal fun JSONObject.copy(): JSONObject = JSONParser().parse(toJSONString()) as JSONObject

internal fun JSONObject.objects(key: String): List<JSONObject> = (this[key] as? JSONArray).orEmpty().filterIsInstance<JSONObject>()
