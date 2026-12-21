package n7.ad2.parser.editor

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import org.json.simple.JSONArray
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser

/** Texts of one hero in one language written by [author]. [revision] grows with every save of a draft. */
internal class HeroTexts(
    val author: String,
    val savedAt: String,
    val edits: Map<String, Edit>,
    val revision: Long = 0,
    val status: Status = Status.DRAFT,
    val comment: String? = null,
) {
    enum class Status { DRAFT, SENT, RETURNED }

    fun with(edits: Map<String, Edit> = this.edits, status: Status = this.status, comment: String? = this.comment) =
        HeroTexts(author, now(), edits, revision + 1, status, comment)

    companion object {
        fun now(): String = Instant.now().toString()
    }
}

internal class Person(val id: String, val name: String, val isOwner: Boolean, val key: String)

internal class Hero(val folder: String, val name: String, val attribute: String)

/**
 * Files of the panel under the project [root]:
 *  - `core/parser/verified/<hero>/<lang>.json` — accepted texts, they are in git and the parser lays them over new data;
 *  - `core/database/src/main/assets/heroes/<hero>/<lang>/description.json` — what the app shows, changed on accept;
 *  - `.hero-editor/` — drafts, access keys and a copy of every sent, accepted and discarded draft, not in git.
 */
internal class EditorStore(root: File) {

    private val assets = File(root, "core/database/src/main/assets")
    private val verified = File(root, "core/parser/verified")
    private val data = File(root, ".hero-editor")
    private val peopleFile = File(data, "people.json")

    val heroes: List<Hero> by lazy {
        readArray(File(assets, "heroes/list.json")).filterIsInstance<JSONObject>().map { hero ->
            val name = hero["name"] as String
            Hero(name.lowercase().replace(" ", "_"), name, hero["attribute"] as String)
        }
    }

    // ===== texts =====

    fun description(hero: String, lang: String): JSONObject = readObject(descriptionFile(hero, lang)) ?: error("нет данных $hero/$lang")

    /** The description without the texts of people. */
    fun source(hero: String, lang: String): JSONObject = HeroEdits.revert(description(hero, lang), accepted(hero, lang)?.edits.orEmpty())

    fun accepted(hero: String, lang: String): HeroTexts? = readTexts(acceptedFile(hero, lang))

    fun draft(hero: String, lang: String): HeroTexts? = readTexts(draftFile(hero, lang))

    fun saveDraft(hero: String, lang: String, texts: HeroTexts) = write(draftFile(hero, lang), texts.toJson())

    fun discardDraft(hero: String, lang: String) {
        archive(hero, lang, "discarded")
        draftFile(hero, lang).delete()
    }

    /** The draft replaces the accepted texts as a whole: a field left out of it goes back to the text of the parser. */
    fun accept(hero: String, lang: String) {
        val draft = draft(hero, lang) ?: error("нечего принимать")
        val result = HeroEdits.apply(source(hero, lang), draft.edits)
        archive(hero, lang, "accepted")
        if (draft.edits.isEmpty()) acceptedFile(hero, lang).delete() else write(acceptedFile(hero, lang), draft.toJson(isAccepted = true))
        write(descriptionFile(hero, lang), result.description.toJSONString())
        draftFile(hero, lang).delete()
    }

    /** For the parser: [source] is a fresh description, the result has the accepted texts in it. */
    fun withVerified(hero: String, lang: String, source: JSONObject): JSONObject {
        val texts = accepted(hero, lang) ?: return source
        val result = HeroEdits.apply(source, texts.edits)
        if (result.stale.isNotEmpty()) println("  ⚠ $lang: the patch changed texts people checked, check them again: ${result.stale.joinToString()}")
        // a reverted wiki block must be the one the wiki has now
        val edits = texts.edits.mapValues { (path, edit) -> if (path in result.stale) edit else Edit(edit.value, HeroEdits.read(source, path)) }
        val updated = HeroTexts(texts.author, texts.savedAt, edits)
        if (updated.toJson(isAccepted = true) != texts.toJson(isAccepted = true)) write(acceptedFile(hero, lang), updated.toJson(isAccepted = true))
        return result.description
    }

    fun archive(hero: String, lang: String, reason: String) {
        val file = draftFile(hero, lang).takeIf { it.exists() } ?: return
        val copy = File(data, "history/$hero/$lang-${HeroTexts.now().replace(":", "-")}-$reason.json")
        copy.parentFile.mkdirs()
        file.copyTo(copy, overwrite = true)
    }

    private class Summary(val modified: Long, val hasGuide: Boolean, val verified: Int)

    private val summaries = mutableMapOf<String, Summary>()

    /** Does the hero have a guide text and how many places of it are checked by people. */
    fun summary(hero: String, lang: String): Pair<Boolean, Int> {
        val file = descriptionFile(hero, lang)
        val summary = summaries["$hero/$lang"]?.takeIf { it.modified == file.lastModified() } ?: run {
            val description = description(hero, lang)
            Summary(file.lastModified(), HeroEdits.read(description, "guide") != null, (description[HeroEdits.VERIFIED] as? JSONArray).orEmpty().size)
                .also { summaries["$hero/$lang"] = it }
        }
        return summary.hasGuide to summary.verified
    }

    private fun descriptionFile(hero: String, lang: String) = File(assets, "heroes/$hero/$lang/description.json")
    private fun acceptedFile(hero: String, lang: String) = File(verified, "$hero/$lang.json")
    private fun draftFile(hero: String, lang: String) = File(data, "drafts/$hero/$lang.json")

    // ===== pictures =====

    private val picture = Regex("""(heroes/[^/\\]+/(minimap|full)|items/[^/\\]+/full|images/abilities/\w+)\.webp""")

    fun picture(path: String): File? = path.takeIf { picture.matches(it) && ".." !in it }?.let { File(assets, it) }?.takeIf { it.isFile }

    /** Heroes and items to pick from, with the name and the icon a guide stores. */
    val catalog: JSONObject by lazy {
        fun entries(all: List<Pair<String, String>>) = JSONArray().apply {
            all.filter { (_, icon) -> picture(icon) != null }.sortedBy { it.first }.forEach { (name, icon) ->
                add(JSONObject().apply {
                    put("name", name)
                    put("icon", icon)
                })
            }
        }
        val items = readObject(File(assets, "items/names.json"))?.byName().orEmpty()
        JSONObject().apply {
            put("heroes", entries(heroes.map { it.name to "heroes/${it.folder}/minimap.webp" }))
            put("items", entries(items.map { (folder, name) -> name as String to "items/$folder/full.webp" }))
        }
    }

    // ===== people =====

    /** The owner is made on the first run. */
    fun people(): List<Person> {
        if (!peopleFile.exists()) writePeople(listOf(person("Владелец", isOwner = true)))
        return readArray(peopleFile).filterIsInstance<JSONObject>().map { Person(it["id"] as String, it["name"] as String, it["owner"] == true, it["key"] as String) }
    }

    fun invite(name: String): Person = person(name, isOwner = false).also { writePeople(people() + it) }

    fun remove(id: String) = writePeople(people().filter { it.id != id || it.isOwner })

    private fun person(name: String, isOwner: Boolean) = Person(random(6), name, isOwner, random(24))

    private fun random(bytes: Int): String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(bytes).also(SecureRandom()::nextBytes))

    private fun writePeople(people: List<Person>) = write(
        peopleFile,
        JSONArray().apply {
            people.forEach { person ->
                add(JSONObject().apply {
                    put("id", person.id)
                    put("name", person.name)
                    put("owner", person.isOwner)
                    put("key", person.key)
                })
            }
        }.pretty(),
    )

    // ===== files =====

    private fun HeroTexts.toJson(isAccepted: Boolean = false): String = JSONObject().apply {
        put("author", author)
        put("savedAt", savedAt)
        if (!isAccepted) {
            put("revision", revision)
            put("status", status.name.lowercase())
            put("comment", comment)
        }
        put("fields", JSONObject().apply {
            edits.forEach { (path, edit) ->
                put(path, JSONObject().apply {
                    put("value", edit.value)
                    put("source", edit.source)
                })
            }
        })
    }.pretty()

    private fun readTexts(file: File): HeroTexts? {
        val json = readObject(file) ?: return null
        return HeroTexts(
            author = json["author"] as String,
            savedAt = json["savedAt"] as String,
            edits = (json["fields"] as JSONObject).byName().mapValues { (_, edit) -> (edit as JSONObject).let { Edit(it["value"], it["source"]) } },
            revision = json["revision"] as? Long ?: 0,
            status = (json["status"] as? String)?.let { HeroTexts.Status.valueOf(it.uppercase()) } ?: HeroTexts.Status.DRAFT,
            comment = json["comment"] as? String,
        )
    }

    private fun readObject(file: File): JSONObject? = file.takeIf { it.exists() }?.let { JSONParser().parse(it.readText()) as JSONObject }

    private fun readArray(file: File): JSONArray = JSONParser().parse(file.readText()) as JSONArray

    /** Through a temporary file: a crash in the middle must not cost a person their texts. */
    private fun write(file: File, text: String) {
        file.parentFile.mkdirs()
        val temporary = File(file.parentFile, "${file.name}.tmp").apply { writeText(text) }
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}

/** Sorted keys and a line per value, so git shows what a person changed. */
internal fun Any?.pretty(indent: String = ""): String {
    val inner = "$indent  "
    return when (this) {
        is Map<*, *> -> if (isEmpty()) "{}" else entries.sortedBy { it.key as String }
            .joinToString(",\n", "{\n", "\n$indent}") { (key, value) -> "$inner\"${JSONObject.escape(key as String)}\": ${value.pretty(inner)}" }
        is List<*> -> if (isEmpty()) "[]" else joinToString(",\n", "[\n", "\n$indent]") { "$inner${it.pretty(inner)}" }
        is String -> "\"${JSONObject.escape(this)}\""
        else -> toString()
    }
}
