package n7.ad2.catalog

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.DigestInputStream
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.util.Base64
import java.util.zip.ZipInputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class Archive(val sha256: String, val bytes: Long) {
    init {
        require(sha256.matches(Regex("[a-f0-9]{64}")) && bytes in 1..32_000_000L)
    }
}

@Serializable
internal data class Manifest(
    val format: Int,
    val revision: Long,
    val patch: String,
    val minAppVersion: Long,
    val data: Archive,
    val images: Archive,
)

@Serializable
private data class Envelope(val payload: String, val signature: String)

internal data class Snapshot(val manifest: Manifest, val data: File, val images: File)

/** Immutable directories shared by revisions. Only the small signed pointer changes at commit. */
internal class CatalogStore(private val root: File, private val key: PublicKey, private val version: Long) {
    private val pointer = root.resolve("current")
    private val previous = root.resolve("previous")
    private val json = Json { ignoreUnknownKeys = true }

    private fun decode(bytes: ByteArray): Snapshot {
        val envelope = json.decodeFromString<Envelope>(bytes.decodeToString())
        val content = Base64.getDecoder().decode(envelope.payload)
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(key)
        verifier.update(content)
        require(verifier.verify(Base64.getDecoder().decode(envelope.signature))) { "Invalid catalog signature" }
        val manifest = json.decodeFromString<Manifest>(content.decodeToString())
        require(manifest.format == 1 && manifest.revision > 0 && manifest.patch.length in 1..32)
        require(manifest.minAppVersion <= version) { "Newer AD2 required" }
        return Snapshot(manifest, root.resolve("data-${manifest.data.sha256}"), root.resolve("images-${manifest.images.sha256}"))
    }

    private fun read(file: File): Snapshot? = if (!file.isFile) null else runCatching {
        decode(file.readBytes()).takeIf { it.data.resolve("heroes/list.json").isFile && it.images.isDirectory }
    }.getOrNull()

    fun current(): Snapshot? = read(pointer) ?: read(previous)

    @Synchronized
    fun restore() {
        Files.deleteIfExists(previous.toPath())
        Files.deleteIfExists(pointer.toPath())
    }

    /** Never delete directories in use by the foreground process, even on a second download. */
    @Synchronized
    fun prune(inUse: Snapshot?) {
        val keep = listOfNotNull(inUse, read(pointer), read(previous)).flatMap { listOf(it.data, it.images) }
        root.listFiles()?.filter { it.isDirectory && it !in keep }?.forEach { it.deleteRecursively() }
    }

    @Synchronized
    fun update(fetch: (String) -> InputStream): Snapshot {
        val bytes = fetch("manifest.json").use { it.readNBytes(16_385) }
        require(bytes.size <= 16_384)
        val next = decode(bytes)
        val old = current()
        if (old != null && old.manifest.revision >= next.manifest.revision) return old
        root.mkdirs()
        val tmp = root.resolve("incoming")
        try {
            install(next.manifest.data, next.data, false, tmp, fetch)
            install(next.manifest.images, next.images, true, tmp, fetch)
            validateCatalog(next)
            if (read(pointer) != null) replace(previous, pointer.readBytes())
            replace(pointer, bytes)
            return next
        } finally {
            tmp.deleteRecursively()
        }
    }

    private fun replace(target: File, bytes: ByteArray) {
        val pending = root.resolve("pending")
        pending.outputStream().use {
            it.write(bytes)
            it.fd.sync()
        }
        Files.move(pending.toPath(), target.toPath(), ATOMIC_MOVE)
    }

    private fun install(archive: Archive, dest: File, images: Boolean, tmp: File, fetch: (String) -> InputStream) {
        if (dest.isDirectory) return
        if (tmp.exists()) check(tmp.deleteRecursively())
        check(tmp.mkdirs())
        val download = tmp.resolve("archive.zip")
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(fetch("${archive.sha256}.zip"), digest).use { input ->
            download.outputStream().use { require(input.copyLimited(it, archive.bytes) == archive.bytes) }
        }
        require(digest.digest().joinToString("") { "%02x".format(it) } == archive.sha256) { "Wrong catalog hash" }
        val expanded = tmp.resolve("expanded")
        var remaining = 96_000_000L
        var entries = 0
        ZipInputStream(download.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val path = entry.name
                require(++entries <= 6000 && !entry.isDirectory && safePath(path))
                require(if (images) path.endsWith(".webp") || path.endsWith(".png") else path.endsWith(".json"))
                val file = expanded.resolve(path)
                file.parentFile?.mkdirs()
                require(file.createNewFile())
                val count = file.outputStream().use { zip.copyLimited(it, minOf(remaining, 4_000_000L)) }
                require(count > 0)
                remaining -= count
            }
        }
        require(entries > 0)
        Files.move(expanded.toPath(), dest.toPath(), ATOMIC_MOVE)
    }
}

internal fun safePath(path: String): Boolean =
    path.length <= 240 && '\\' !in path && '\u0000' !in path &&
        path.substringBefore('/') in setOf("heroes", "items", "images") &&
        path.split('/').none { it.isEmpty() || it == "." || it == ".." }

private fun InputStream.copyLimited(output: OutputStream, limit: Long): Long {
    var total = 0L
    val buffer = ByteArray(16384)
    while (true) {
        val read = read(buffer)
        if (read == -1) return total
        total += read
        require(total <= limit) { "Catalog size limit exceeded" }
        output.write(buffer, 0, read)
    }
}
