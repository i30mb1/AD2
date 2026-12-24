package n7.ad2.games.internal.data

import android.content.Context
import java.io.IOException

internal class ContextAssets(context: Context) : Assets {

    private val assets = context.assets

    override fun read(path: String): String? = try {
        assets.open(path).use { it.readBytes().decodeToString() }
    } catch (_: IOException) {
        null
    }

    override fun list(folder: String): List<String> = assets.list(folder).orEmpty().toList()
}
