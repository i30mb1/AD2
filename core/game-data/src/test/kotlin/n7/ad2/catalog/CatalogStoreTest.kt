package n7.ad2.catalog

import java.io.ByteArrayOutputStream
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CatalogStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val keys = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
    private val store by lazy { CatalogStore(folder.root, keys.public, 1021) }
    private val files = mutableMapOf<String, ByteArray>()
    private val requests = mutableListOf<String>()
    private val art = mapOf("heroes/kez/full.webp" to "icon", "items/blink/full.webp" to "icon")
    private val data = mapOf(
        "heroes/list.json" to """[{"name":"Kez","key":"npc_dota_hero_kez","attribute":"agility"}]""",
        "items/list.json" to """[{"name":"blink","type":"Equipment"}]""",
        "items/names.json" to """{"blink":"Blink"}""",
        "items/blink/ru/description.json" to """{"name":"Blink","cost":"100"}""",
        "items/blink/en/description.json" to """{"name":"Blink","cost":"100"}""",
        "heroes/kez/ru/description.json" to """{"schema":3,"name":"Kez","abilities":[{}]}""",
        "heroes/kez/en/description.json" to """{"schema":3,"name":"Kez","abilities":[{}]}""",
    )

    private fun archive(entries: Map<String, String>): String {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, value) ->
                zip.putNextEntry(ZipEntry(name).apply { time = 946684800000L })
                zip.write(value.toByteArray())
                zip.closeEntry()
            }
        }
        val payload = bytes.toByteArray()
        val hash = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        files["$hash.zip"] = payload
        return """{"sha256":"$hash","bytes":${payload.size}}"""
    }

    private fun publish(revision: Long, entries: Map<String, String> = data, format: Int = 1, minApp: Int = 1021, images: Map<String, String> = art) {
        val content = """{"format":$format,"revision":$revision,"patch":"7.41f","minAppVersion":$minApp,"data":${archive(entries)},"images":${archive(images)}}""".toByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(keys.private)
            update(content)
            sign()
        }
        val encoder = Base64.getEncoder()
        files["manifest.json"] = """{"payload":"${encoder.encodeToString(content)}","signature":"${encoder.encodeToString(signature)}"}""".toByteArray()
    }

    private fun update() = store.update { path ->
        requests.add(path)
        files.getValue(path).inputStream()
    }

    @Test fun installsOfflineSkipsUnchangedAndReusesGraphics() {
        assertNull(store.current())
        publish(1)
        update()
        val old = store.current()!!
        assertEquals(1L, old.manifest.revision)
        assertTrue(old.images.resolve("heroes/kez/full.webp").isFile)
        requests.clear()
        update()
        assertEquals(listOf("manifest.json"), requests)
        requests.clear()
        publish(2, data + ("items/blink/ru/description.json" to """{"name":"Blink","cost":"75"}"""))
        update()
        assertEquals(2, requests.size)
        assertEquals(2L, CatalogStore(folder.root, keys.public, 1021).current()!!.manifest.revision)
        assertTrue(old.data.resolve("items/blink/ru/description.json").readText().contains("100"))
        store.restore()
        assertNull(store.current())
    }

    @Test fun invalidUpdatesLeaveLastGoodCatalogUsable() {
        publish(10)
        update()
        fun reject() {
            assertTrue(runCatching { update() }.isFailure)
            assertEquals(10L, store.current()!!.manifest.revision)
        }
        publish(11, minApp = 1022)
        reject()
        publish(11, format = 2)
        reject()
        publish(11, data - "heroes/kez/en/description.json")
        reject()
        publish(11, data + ("../../outside.json" to "{}"))
        reject()
        publish(11, images = art - "items/blink/full.webp")
        reject()
        publish(11, data + ("items/list.json" to "[]"))
        reject()
        publish(11)
        files["manifest.json"] = files.getValue("manifest.json").decodeToString().replace("payload\":\"", "payload\":\"AAAA").toByteArray()
        reject()
        publish(9)
        update()
        assertEquals(10L, store.current()!!.manifest.revision)
    }

    @Test fun badPointerFallsBackAndPruningProtectsActiveSession() {
        publish(1)
        val active = update()
        publish(2, data + ("items/blink/en/description.json" to """{"name":"Blink","cost":"91"}"""))
        update()
        publish(3, data + ("items/blink/en/description.json" to """{"name":"Blink","cost":"83"}"""))
        update()
        store.prune(active)
        assertTrue(active.data.isDirectory)
        folder.root.resolve("current").writeText("broken")
        assertEquals(2L, store.current()!!.manifest.revision)
        store.prune(null)
        assertFalse(active.data.exists())
        assertTrue(store.current()!!.images.isDirectory)
    }

    @Test fun rejectsOversizeManifestAndUnknownPublisherBeforeFetchingArchives() {
        publish(1)
        val otherKey = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val untrusted = CatalogStore(folder.root, otherKey.public, 1021)
        assertTrue(runCatching {
            untrusted.update {
                requests += it
                files.getValue(it).inputStream()
            }
        }.isFailure)
        assertEquals(listOf("manifest.json"), requests)
        files["manifest.json"] = ByteArray(16385)
        assertTrue(runCatching { update() }.isFailure)
        assertNull(store.current())
    }

    @Test fun corruptOrInterruptedDownloadCannotReplaceData() {
        publish(1)
        update()
        val changed = data + ("items/blink/en/description.json" to """{"name":"Blink","cost":"76"}""")
        publish(2, changed)
        val hash = files.keys.last { it.endsWith(".zip") }
        val original = files.getValue(hash)
        for (invalid in listOf(original.copyOf(10), ByteArray(original.size))) {
            files[hash] = invalid
            assertTrue(runCatching { update() }.isFailure)
            assertEquals(1L, store.current()!!.manifest.revision)
        }
        files[hash] = original
        update()
        assertEquals(2L, store.current()!!.manifest.revision)
    }
}
