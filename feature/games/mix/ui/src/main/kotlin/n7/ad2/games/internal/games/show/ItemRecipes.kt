package n7.ad2.games.internal.games.show

import android.app.Application
import n7.ad2.catalog.GameData
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject

/** Предмет из assets: [key] - папка `items/<key>`, [components] - ключи компонентов (могут повторяться) */
internal data class RecipeItem(val key: String, val title: String, val cost: Int, val components: List<String>) {
    val imageUrl: String get() = "file:///android_asset/items/$key/full.webp"
}

/**
 * Цены и рецепты берутся из той же версии каталога, что и карточки предметов.
 * Кэш живёт до перезапуска процесса вместе с выбранной версией.
 */
internal class ItemRecipes @Inject constructor(private val application: Application) {

    fun all(): List<RecipeItem> = cache ?: synchronized(ItemRecipes) { cache ?: load().also { cache = it } }

    private fun load(): List<RecipeItem> {
        val lang = if (Locale.getDefault().language == "ru") "ru" else "en"
        return GameData.itemKeys(application).sorted().mapNotNull { key ->
            val json = runCatching {
                val input = runCatching { GameData.open(application, "items/$key/$lang/description.json") }
                    .getOrElse { GameData.open(application, "items/$key/en/description.json") }
                JSONObject(input.bufferedReader().use { it.readText() })
            }.getOrNull() ?: return@mapNotNull null
            val components = json.optJSONArray("consistFrom")?.let { array -> List(array.length()) { array.getString(it) } }.orEmpty()
            RecipeItem(key, json.optString("name", key), json.optInt("cost", 0), components)
        }
    }

    private companion object {
        @Volatile var cache: List<RecipeItem>? = null
    }
}
