package n7.ad2.games.internal.games.show

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import n7.ad2.games.internal.data.ASSETS
import n7.ad2.games.internal.data.Assets

/** Предмет из assets: [key] - папка `items/<key>`, [components] - ключи компонентов (могут повторяться) */
internal data class RecipeItem(val key: String, val title: String, val cost: Int, val components: List<String>) {
    val imageUrl: String get() = "${ASSETS}items/$key/full.webp"
}

/**
 * Читает цены и рецепты предметов прямо из assets базы (`items/<key>/<lang>/description.json`, поля cost и consistFrom).
 * Список один на процесс: 240 файлов читаются один раз.
 *
 * @param language of the names, "ru" or "en"
 */
internal class ItemRecipes(private val assets: Assets, private val language: () -> String) {

    suspend fun all(): List<RecipeItem> = lock.withLock { cache ?: load().also { cache = it } }

    /** An item without a file in the language has the English one, a broken file is left out */
    fun load(): List<RecipeItem> {
        val language = language()
        return assets.list("items").sorted().mapNotNull { key ->
            val text = assets.read("items/$key/$language/description.json") ?: assets.read("items/$key/en/description.json")
            text?.let { runCatching { recipeItem(key, it) }.getOrNull() }
        }
    }

    private companion object {
        val lock = Mutex()
        var cache: List<RecipeItem>? = null
    }
}

/** The price is a number in some files and a text in the others */
internal fun recipeItem(key: String, text: String): RecipeItem {
    val json = Json.parseToJsonElement(text).jsonObject
    return RecipeItem(
        key = key,
        title = json["name"]?.jsonPrimitive?.content ?: key,
        cost = json["cost"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
        components = (json["consistFrom"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content },
    )
}
