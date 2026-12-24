package n7.ad2.games.internal.data

import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSBundle

/** Xcode puts the folders of core/database/src/main/assets that are needed into "assets" of the app. */
internal object BundleAssets : Assets {

    override fun read(path: String): String? = try {
        FileSystem.SYSTEM.read(file(path)) { readUtf8() }
    } catch (_: IOException) {
        null
    }

    override fun list(folder: String): List<String> = FileSystem.SYSTEM.listOrNull(file(folder)).orEmpty().map { it.name }

    private fun file(path: String): Path = "${NSBundle.mainBundle.resourcePath}/assets/$path".toPath()
}
