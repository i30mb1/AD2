package n7.ad2.parser.editor

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.util.concurrent.Executors
import kotlin.system.exitProcess
import org.json.simple.JSONArray
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.json.simple.parser.ParseException

/**
 * Panel where people edit guides and descriptions of heroes. It listens on this computer only, other people come
 * through [Tunnel]. Everyone has a link with an own key: an editor writes drafts, the owner also accepts them.
 */
internal class EditorServer(private val store: EditorStore, port: Int) {

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 0)
    private val executor = Executors.newFixedThreadPool(8) { task -> Thread(task).apply { isDaemon = true } }
    private val tunnel = Tunnel { this.port }
    private val languages = setOf("ru", "en")

    val port: Int get() = server.address.port

    fun start() {
        server.executor = executor
        server.createContext("/") { exchange -> exchange.use { handle(it) } }
        server.start()
    }

    fun stop() {
        tunnel.stop()
        server.stop(0)
        executor.shutdown()
    }

    fun openTunnel() = tunnel.start()

    private class Refused(val code: Int, message: String) : Exception(message)

    private fun handle(exchange: HttpExchange) {
        val headers = exchange.responseHeaders
        headers["Content-Security-Policy"] = "default-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"
        headers["X-Content-Type-Options"] = "nosniff"
        headers["Referrer-Policy"] = "no-referrer"
        headers["X-Robots-Tag"] = "noindex"
        try {
            val path = exchange.requestURI.rawPath.split("/").drop(1).map { URLDecoder.decode(it.replace("+", "%2B"), Charsets.UTF_8) }
            when {
                path.first() == "api" -> exchange.json(200, api(exchange, path.drop(1)))
                path.first() == "assets" -> {
                    person(exchange)
                    exchange.file(store.picture(path.drop(1).joinToString("/"))?.readBytes(), "image/webp", "private, max-age=86400")
                }
                else -> page(exchange, path.joinToString("/"))
            }
        } catch (e: Refused) {
            exchange.error(e.code, e.message)
        } catch (e: IllegalArgumentException) {
            exchange.error(400, e.message)
        } catch (e: ParseException) {
            exchange.error(400, "неверный запрос")
        } catch (e: Exception) {
            e.printStackTrace()
            exchange.error(500, "ошибка на сервере: ${e.message}")
        }
    }

    private fun page(exchange: HttpExchange, name: String) {
        val file = pages[name] ?: throw Refused(404, "нет такой страницы")
        exchange.file(javaClass.getResourceAsStream("/editor/${file.first}")?.use { it.readBytes() }, file.second, "no-cache")
    }

    private val pages = mapOf(
        "" to ("index.html" to "text/html; charset=utf-8"),
        "icon.svg" to ("icon.svg" to "image/svg+xml"),
        "style.css" to ("style.css" to "text/css; charset=utf-8"),
    ) + listOf("core.js", "editors.js", "app.js").associateWith { it to "text/javascript; charset=utf-8" }

    private fun key(exchange: HttpExchange): String? = exchange.requestHeaders["Cookie"]?.flatMap { it.split(";") }
        ?.map { it.trim() }?.firstOrNull { it.startsWith("key=") }?.removePrefix("key=")

    private fun person(exchange: HttpExchange): Person = find(key(exchange)) ?: throw Refused(401, "нужна ссылка с ключом")

    private fun find(key: String?): Person? = key?.let { synchronized(store) { store.people() } }
        ?.firstOrNull { java.security.MessageDigest.isEqual(it.key.toByteArray(), key.toByteArray()) }

    private fun api(exchange: HttpExchange, path: List<String>): Any {
        val method = exchange.requestMethod
        // a page of another site can not send this header
        if (method != "GET" && exchange.requestHeaders.getFirst("X-Editor") == null) throw Refused(403, "запрос не из панели")
        if (method == "POST" && path == listOf("login")) return login(exchange)
        val person = person(exchange)
        // files are read and written as a whole, one request after another
        return synchronized(store) {
            when {
                method == "GET" && path == listOf("heroes") -> heroes(person)
                method == "GET" && path == listOf("catalog") -> store.catalog
                path.first() == "hero" && path.size >= 3 -> hero(exchange, person, path[1], path[2], path.getOrNull(3))
                path.first() == "people" -> people(exchange, person, path.getOrNull(1))
                method == "POST" && path == listOf("tunnel") -> {
                    owner(person)
                    if (exchange.body()["on"] == true) tunnel.start() else tunnel.stop()
                    people()
                }
                else -> throw Refused(404, "нет такого запроса")
            }
        }
    }

    private fun owner(person: Person) {
        if (!person.isOwner) throw Refused(403, "это может только владелец")
    }

    private fun login(exchange: HttpExchange): JSONObject {
        val person = find(exchange.body()["key"] as? String) ?: throw Refused(401, "ссылка больше не действует")
        val secure = if (exchange.requestHeaders.getFirst("X-Forwarded-Proto") == "https") "; Secure" else ""
        exchange.responseHeaders["Set-Cookie"] = "key=${person.key}; Path=/; Max-Age=31536000; HttpOnly; SameSite=Strict$secure"
        return json("ok" to true)
    }

    private fun heroes(person: Person) = json(
        "me" to json("name" to person.name, "owner" to person.isOwner),
        "heroes" to store.heroes.map { hero ->
            json(
                "folder" to hero.folder,
                "name" to hero.name,
                "attribute" to hero.attribute,
                "languages" to JSONObject(languages.associateWith { lang -> status(hero.folder, lang) }),
            )
        }.toJsonArray(),
    )

    private fun status(hero: String, lang: String): JSONObject {
        val (hasGuide, verified) = store.summary(hero, lang)
        return json(
            "guide" to hasGuide,
            "verified" to verified,
            "stale" to ((store.accepted(hero, lang)?.edits?.size ?: 0) - verified),
            "draft" to store.draft(hero, lang)?.status?.name?.lowercase(),
        )
    }

    // ===== one hero =====

    private fun hero(exchange: HttpExchange, person: Person, hero: String, lang: String, action: String?): Any {
        if (store.heroes.none { it.folder == hero } || lang !in languages) throw Refused(404, "нет такого героя")
        when (exchange.requestMethod to action) {
            "GET" to null -> Unit
            "PUT" to "draft" -> save(person, hero, lang, exchange.body())
            "DELETE" to "draft" -> store.discardDraft(hero, lang)
            "POST" to "send" -> {
                store.saveDraft(hero, lang, draft(hero, lang).with(status = HeroTexts.Status.SENT, comment = null))
                store.archive(hero, lang, "sent")
            }
            "POST" to "return" -> {
                owner(person)
                val comment = (exchange.body()["comment"] as? String)?.trim()?.take(MAX_COMMENT)
                store.saveDraft(hero, lang, draft(hero, lang).with(status = HeroTexts.Status.RETURNED, comment = comment))
            }
            "POST" to "accept" -> {
                owner(person)
                checkRevision(draft(hero, lang), exchange.body())
                store.accept(hero, lang)
            }
            else -> throw Refused(404, "нет такого запроса")
        }
        return hero(hero, lang)
    }

    private fun draft(hero: String, lang: String) = store.draft(hero, lang) ?: throw Refused(409, "черновика уже нет, обновите страницу")

    private fun checkRevision(draft: HeroTexts?, body: JSONObject) {
        if ((draft?.revision ?: 0L) != body["revision"]) throw Refused(409, "текст уже изменил кто-то другой, обновите страницу")
    }

    private fun save(person: Person, hero: String, lang: String, body: JSONObject) {
        val draft = store.draft(hero, lang)
        checkRevision(draft, body)
        val source = store.source(hero, lang)
        val fields = HeroEdits.fields(source).associateBy { it.path }
        val before = (draft ?: store.accepted(hero, lang))?.edits.orEmpty()
        val sent = body["fields"] as? JSONObject ?: throw IllegalArgumentException("нет полей")
        val edits = sent.byName().entries.associate { (path, item) ->
            val old = before[path]
            val field = fields[path]
            // an ability the game no longer has: the text waits in the file, nobody can change it
            if (field == null && old != null) return@associate path to old
            requireNotNull(field) { "нельзя править $path" }
            val value = EditValue.normalize(field.kind, (item as JSONObject)["value"]) { store.picture(it) != null }
            // without a confirmation a text stays tied to the source it was checked against
            path to Edit(value, if (item["confirmed"] == true || old == null) HeroEdits.read(source, path) else old.source)
        }
        val next = when {
            draft == null -> HeroTexts(person.name, HeroTexts.now(), edits, revision = 1)
            // the owner may fix a typo in a sent text, the author who goes on writing has to send it again
            person.isOwner -> draft.with(edits)
            else -> HeroTexts(person.name, HeroTexts.now(), edits, draft.revision + 1, draft.status.takeIf { it == HeroTexts.Status.RETURNED } ?: HeroTexts.Status.DRAFT, draft.comment)
        }
        store.saveDraft(hero, lang, next)
    }

    private fun hero(folder: String, lang: String): JSONObject {
        val source = store.source(folder, lang)
        val draft = store.draft(folder, lang)
        val accepted = store.accepted(folder, lang)
        val fields = HeroEdits.fields(source)
        val games = fields.filter { it.isGame }.map { it.path }.toSet()
        fun views(edits: Map<String, Edit>) = JSONObject(
            edits.mapValues { (path, edit) ->
                val isStale = fields.none { it.path == path } || (path in games && !HeroEdits.same(HeroEdits.read(source, path), edit.source))
                json("value" to edit.value, "stale" to isStale)
            },
        )
        return json(
            "folder" to folder,
            "lang" to lang,
            "source" to source,
            "editable" to fields.map { json("path" to it.path, "kind" to it.kind.name.lowercase(), "game" to it.isGame, "source" to HeroEdits.read(source, it.path)) }.toJsonArray(),
            "fields" to views((draft ?: accepted)?.edits.orEmpty()),
            "accepted" to accepted?.let { json("author" to it.author, "savedAt" to it.savedAt, "fields" to views(it.edits)) },
            "draft" to draft?.let {
                json("author" to it.author, "savedAt" to it.savedAt, "revision" to it.revision, "status" to it.status.name.lowercase(), "comment" to it.comment)
            },
            "status" to status(folder, lang),
        )
    }

    // ===== access =====

    private fun people(exchange: HttpExchange, person: Person, id: String?): Any {
        owner(person)
        when (exchange.requestMethod) {
            "GET" -> Unit
            "POST" -> {
                val name = (exchange.body()["name"] as? String)?.trim()?.take(MAX_NAME).orEmpty()
                require(name.isNotEmpty()) { "напишите имя" }
                store.invite(name)
            }
            "DELETE" -> {
                require(store.people().none { it.id == id && it.isOwner }) { "владельца удалить нельзя" }
                store.remove(id.orEmpty())
            }
            else -> throw Refused(404, "нет такого запроса")
        }
        return people()
    }

    private fun people() = json(
        "people" to store.people().map { json("id" to it.id, "name" to it.name, "owner" to it.isOwner, "key" to it.key) }.toJsonArray(),
        "tunnel" to json("on" to tunnel.isOn, "url" to tunnel.url, "error" to tunnel.error),
    )

    // ===== http =====

    private fun json(vararg values: Pair<String, Any?>) = JSONObject(values.toMap())

    private fun List<Any?>.toJsonArray(): JSONArray = JSONArray().also { it.addAll(this) }

    private fun HttpExchange.body(): JSONObject {
        val bytes = requestBody.readNBytes(MAX_BODY + 1)
        if (bytes.size > MAX_BODY) throw Refused(413, "слишком большой текст")
        return JSONParser().parse(bytes.toString(Charsets.UTF_8)) as? JSONObject ?: throw IllegalArgumentException("неверный запрос")
    }

    private fun HttpExchange.json(code: Int, value: Any) {
        responseHeaders["Cache-Control"] = "no-store"
        bytes(code, value.toString().toByteArray(), "application/json; charset=utf-8")
    }

    private fun HttpExchange.error(code: Int, message: String?) = json(code, json("error" to message))

    private fun HttpExchange.file(bytes: ByteArray?, type: String, cache: String) {
        if (bytes == null) throw Refused(404, "нет такого файла")
        responseHeaders["Cache-Control"] = cache
        bytes(200, bytes, type)
    }

    private fun HttpExchange.bytes(code: Int, bytes: ByteArray, type: String) {
        responseHeaders["Content-Type"] = type
        sendResponseHeaders(code, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        if (bytes.isNotEmpty()) responseBody.write(bytes)
    }

    private companion object {
        const val MAX_BODY = 1_000_000
        const val MAX_COMMENT = 1_000
        const val MAX_NAME = 40
    }
}

/** `hero-editor.bat` runs it from the project root. `--tunnel` opens the panel to the internet at once. */
fun main(args: Array<String>) {
    val store = EditorStore(File(System.getProperty("user.dir")))
    val server = try {
        EditorServer(store, PORT).apply { start() }
    } catch (e: java.net.BindException) {
        println("Панель уже запущена, порт $PORT занят")
        exitProcess(1)
    }
    Runtime.getRuntime().addShutdownHook(Thread(server::stop))
    val link = "http://127.0.0.1:$PORT/#key=${store.people().first { it.isOwner }.key}"
    println("Панель работает. Ваша ссылка владельца, никому её не давайте:\n$link")
    if ("--tunnel" in args) server.openTunnel()
    if ("--open" in args) runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(link)) }
    Thread.currentThread().join()
}

private const val PORT = 8742
