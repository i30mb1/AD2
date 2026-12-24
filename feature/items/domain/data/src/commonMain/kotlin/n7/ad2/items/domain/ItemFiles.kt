package n7.ad2.items.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.items.domain.model.Item

/** An item and the section of the shop it lies in. */
@Serializable
data class ListedItem(val name: String, val type: String)

/** What the files of the app say about the items. [readAsset] gives the text of a file by its path in the assets and fails when there is no such file. */
class ItemFiles(private val readAsset: (path: String) -> String) {

    private val json = Json { ignoreUnknownKeys = true }

    /** `items/names.json` produced by core/parser: asset key -> display name. */
    private val titles: Map<String, String> by lazy { runCatching { json.decodeFromString<Map<String, String>>(readAsset("items/names.json")) }.getOrDefault(emptyMap()) }

    /** Items added since 2023 and the ones that moved to another section, not the whole shop. */
    fun readList(): List<ListedItem> = runCatching { json.decodeFromString<List<ListedItem>>(readAsset("items/list.json")) }.getOrDefault(emptyList())

    /** Items that left the game. */
    fun readRemoved(): List<String> = runCatching { json.decodeFromString<List<String>>(readAsset("items/removed.json")) }.getOrDefault(emptyList())

    /** The whole shop in the order it is shown, only the iPhone has this file. */
    internal fun readShop(): List<ListedItem> = json.decodeFromString(readAsset("items/shop.json"))

    /** The price is the same in every language, the English file is the one every item has. */
    fun readCost(key: String): Int? = runCatching { parseItemCost(readAsset("items/$key/en/description.json")) }.getOrNull()

    /** [cost] gives the price by the asset key. */
    fun toItem(listed: ListedItem, viewedByUser: Boolean, cost: (key: String) -> Int? = ::readCost): Item {
        val key = listed.name.lowercase().replace(" ", "_")
        return Item(
            name = listed.name,
            title = titles[key] ?: key.toTitle(),
            imageUrl = "file:///android_asset/items/$key/full.webp",
            type = listed.type,
            viewedByUser = viewedByUser,
            cost = cost(key),
        )
    }

    private fun String.toTitle(): String = split('_').joinToString(" ") { word -> word.replaceFirstChar(Char::uppercaseChar) }
}

private val costRegex = Regex(""""cost"\s*:\s*"(\d+)"""")

/** The price from the text of an item's `description.json`, null when the item is not sold (the game writes 0) or has no price. */
internal fun parseItemCost(json: String): Int? = costRegex.find(json)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
