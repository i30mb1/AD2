package n7.ad2.catalog

import android.content.Context
import java.io.File
import java.io.InputStream

/** Pin one generation for the lifetime of lists, Coil requests and cached quiz recipes. */
object GameData {
    internal var active: Snapshot? = null
        private set

    internal fun start(snapshot: Snapshot?) {
        active = snapshot
    }

    fun open(context: Context, path: String): InputStream {
        val catalog = active
        if (catalog != null && safePath(path)) {
            if (path.endsWith("/description.json") || path in indices) return catalog.data.resolve(path).inputStream()
            image(path)?.let { return it.inputStream() }
        }
        // Voice lines and unrelated app resources stay in the APK.
        return context.assets.open(path)
    }

    fun image(path: String): File? {
        val catalog = active ?: return null
        if (!safePath(path) || !(path.endsWith(".webp") || path.endsWith(".png"))) return null
        return catalog.images.resolve(path).takeIf { it.isFile }
    }

    fun itemKeys(context: Context): List<String> {
        val catalog = active ?: return context.assets.list("items").orEmpty().toList()
        return catalog.data.resolve("items").listFiles().orEmpty().filter { it.isDirectory }.map { it.name }
    }

    private val indices = setOf("heroes/list.json", "items/list.json", "items/names.json")
}
