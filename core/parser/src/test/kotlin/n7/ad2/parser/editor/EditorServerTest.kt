package n7.ad2.parser.editor

import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import org.json.simple.JSONArray
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The panel over http, as a browser uses it: a friend writes, the owner accepts, the files of the app change. */
class EditorServerTest {

    @get:Rule val folder = TemporaryFolder()

    private val client = HttpClient.newHttpClient()
    private lateinit var store: EditorStore
    private lateinit var server: EditorServer
    private lateinit var owner: String
    private lateinit var friend: String

    private val heroFolder = "bex_&_bogg"
    private val heroUrl = "/api/hero/bex_%26_bogg/ru"
    private fun asset() = File(folder.root, "core/database/src/main/assets/heroes/$heroFolder/ru/description.json")
    private fun verified() = File(folder.root, "core/parser/verified/$heroFolder/ru.json")
    private fun description() = JSONParser().parse(asset().readText()) as JSONObject

    @Before
    fun start() {
        val heroes = File(folder.root, "core/database/src/main/assets/heroes").apply { mkdirs() }
        File(heroes, "list.json").writeText("""[{"name":"Bex & Bogg","attribute":"intelligence","key":"npc_dota_hero_bex"}]""")
        File(heroes, "$heroFolder/minimap.webp").apply { parentFile.mkdirs() }.writeText("icon")
        File(folder.root, "core/database/src/main/assets/items").mkdirs()
        File(folder.root, "core/database/src/main/assets/items/names.json").writeText("""{}""")
        File(folder.root, "local.properties").writeText("KEY_PASSWORD=secret")
        listOf("ru", "en").forEach { lang ->
            File(heroes, "$heroFolder/$lang/description.json").apply { parentFile.mkdirs() }
                .writeText("""{"name":"Bex & Bogg","short":"Short","bio":"Bio","trivia":[],"abilities":[],"talents":[],"wiki":{},"changes":[]}""")
        }
        store = EditorStore(folder.root)
        owner = store.people().single { it.isOwner }.key
        friend = store.invite("Друг").key
        server = EditorServer(store, port = 0).apply { start() }
    }

    @After
    fun stop() = server.stop()

    private fun send(method: String, path: String, key: String?, body: String? = null, isPanel: Boolean = true): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:${server.port}$path"))
            .method(method, body?.let { HttpRequest.BodyPublishers.ofString(it) } ?: HttpRequest.BodyPublishers.noBody())
        if (key != null) request.header("Cookie", "key=$key")
        if (isPanel) request.header("X-Editor", "1")
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun HttpResponse<String>.json() = JSONParser().parse(body()) as JSONObject
    private fun revision(key: String) = (send("GET", heroUrl, key).json()["draft"] as JSONObject)["revision"]
    private fun save(key: String, text: String, revision: Any = 0) =
        send("PUT", "$heroUrl/draft", key, """{"revision":$revision,"fields":{"short":{"value":"$text","confirmed":true}}}""")

    @Test
    fun `the page is served with its style and scripts`() {
        val page = send("GET", "/", null).body()
        val links = Regex("""(?:src|href)="(/[^"]+)"""").findAll(page).map { it.groupValues[1] }.toList()

        assertEquals(listOf("/icon.svg", "/style.css", "/core.js", "/editors.js", "/app.js"), links)
        links.forEach { assertEquals(it, 200, send("GET", it, null).statusCode()) }
    }

    @Test
    fun `nothing is served without a key`() {
        assertEquals(401, send("GET", "/api/heroes", null).statusCode())
        assertEquals(401, send("GET", heroUrl, "wrong").statusCode())
        assertEquals(401, send("GET", "/assets/heroes/bex_%26_bogg/minimap.webp", null).statusCode())
        assertEquals(200, send("GET", "/", null).statusCode())
    }

    @Test
    fun `a friend writes, the owner accepts, the app file changes and keeps the rest`() {
        assertEquals(200, save(friend, "Моё описание").statusCode())
        assertEquals("the app waits for the owner", "Short", description()["short"])

        assertEquals(200, send("POST", "$heroUrl/send", friend, "{}").statusCode())
        assertEquals(200, send("POST", "$heroUrl/accept", owner, """{"revision":${revision(owner)}}""").statusCode())

        assertEquals("Моё описание", description()["short"])
        assertEquals("Bio", description()["bio"])
        assertEquals(listOf("short"), description()["verified"])
        assertTrue(verified().readText().contains("Друг"))
        assertEquals(null, send("GET", heroUrl, friend).json()["draft"])
    }

    @Test
    fun `a friend can not accept, invite or open the tunnel`() {
        save(friend, "Моё")
        assertEquals(403, send("POST", "$heroUrl/accept", friend, """{"revision":${revision(friend)}}""").statusCode())
        assertEquals(403, send("POST", "$heroUrl/return", friend, """{"comment":"x"}""").statusCode())
        assertEquals(403, send("POST", "/api/people", friend, """{"name":"Ещё"}""").statusCode())
        assertEquals(403, send("GET", "/api/people", friend).statusCode())
        assertEquals("Short", description()["short"])
    }

    @Test
    fun `the owner accepts only what they saw`() {
        save(friend, "Первое")
        val seen = revision(owner)
        save(friend, "Второе", seen!!)
        assertEquals(409, send("POST", "$heroUrl/accept", owner, """{"revision":$seen}""").statusCode())
        // the same for two people writing at once
        assertEquals(409, save(owner, "Третье", seen).statusCode())
    }

    @Test
    fun `accepted texts survive the parser and a wrong patch text is offered again`() {
        save(friend, "Моё описание")
        send("POST", "$heroUrl/accept", owner, """{"revision":${revision(owner)}}""")

        val same = JSONParser().parse("""{"name":"Bex & Bogg","short":"Short","bio":"New bio","trivia":[],"abilities":[],"talents":[],"wiki":{}}""") as JSONObject
        assertEquals("Моё описание", store.withVerified(heroFolder, "ru", same)["short"])

        val patched = same.copy().apply { put("short", "Short 7.43") }
        val result = store.withVerified(heroFolder, "ru", patched)
        assertEquals("Short 7.43", result["short"])
        asset().writeText(result.toJSONString())

        fun shortField() = (send("GET", heroUrl, friend).json()["fields"] as JSONObject)["short"] as JSONObject
        assertEquals(true, shortField()["stale"])
        assertEquals("Моё описание", shortField()["value"])
        // an autosave of another field does not pass the old text off as checked
        send("PUT", "$heroUrl/draft", friend, """{"revision":0,"fields":{"short":{"value":"Моё описание","confirmed":false},"bio":{"value":"Моя","confirmed":true}}}""")
        assertEquals(true, shortField()["stale"])
    }

    @Test
    fun `returned with a comment`() {
        save(friend, "Моё")
        send("POST", "$heroUrl/send", friend, "{}")
        assertEquals(200, send("POST", "$heroUrl/return", owner, """{"comment":"Добавь примеры"}""").statusCode())
        val draft = send("GET", heroUrl, friend).json()["draft"] as JSONObject
        assertEquals("returned", draft["status"])
        assertEquals("Добавь примеры", draft["comment"])
    }

    @Test
    fun `only pictures of the app are served and only its heroes are written`() {
        assertEquals(200, send("GET", "/assets/heroes/bex_%26_bogg/minimap.webp", friend).statusCode())
        listOf("/assets/heroes/list.json", "/assets/heroes/..%2F..%2F..%2F..%2F..%2F..%2Flocal.properties", "/assets/../../../../../local.properties", "/..%2Flocal.properties").forEach { path ->
            val response = send("GET", path, friend)
            assertEquals(path, 404, response.statusCode())
            assertFalse(response.body().contains("secret"))
        }
        assertEquals(404, send("PUT", "/api/hero/..%2F..%2Fx/ru/draft", friend, """{"revision":0,"fields":{}}""").statusCode())
        assertEquals(400, send("PUT", "$heroUrl/draft", friend, """{"revision":0,"fields":{"stats":{"value":"x","confirmed":true}}}""").statusCode())
        assertEquals(400, send("PUT", "$heroUrl/draft", friend, "not json").statusCode())
    }

    @Test
    fun `another site can not write with the cookie of a person`() {
        assertEquals(403, send("POST", "$heroUrl/send", friend, "{}", isPanel = false).statusCode())
    }

    @Test
    fun `a removed person loses access and the owner stays`() {
        val people = JSONParser().parse(send("GET", "/api/people", owner).body()) as JSONObject
        val ids = (people["people"] as JSONArray).filterIsInstance<JSONObject>().associate { it["name"] to it["id"] }
        assertEquals(200, send("DELETE", "/api/people/${ids["Друг"]}", owner).statusCode())
        assertEquals(401, send("GET", "/api/heroes", friend).statusCode())
        assertEquals(400, send("DELETE", "/api/people/${ids.entries.first { it.key != "Друг" }.value}", owner).statusCode())
    }

    @Test
    fun `the key from the link becomes a cookie scripts can not read`() {
        val response = send("POST", "/api/login", null, """{"key":"$friend"}""")
        val cookie = response.headers().firstValue("Set-Cookie").get()
        assertTrue(cookie, cookie.contains("HttpOnly") && cookie.contains("SameSite=Strict"))
        assertEquals(401, send("POST", "/api/login", null, """{"key":"wrong"}""").statusCode())
    }
}
