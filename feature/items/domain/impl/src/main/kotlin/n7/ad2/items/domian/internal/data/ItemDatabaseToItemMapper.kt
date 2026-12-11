package n7.ad2.items.domian.internal.data

import n7.ad2.items.domain.model.Item
import n7.ad2.items.domian.internal.data.db.ItemDatabase

private val costRegex = Regex(""""cost"\s*:\s*"(\d+)"""")

/** The price from the text of an item's `description.json`, null when the item is not sold (the game writes 0) or has no price. */
internal fun parseItemCost(json: String): Int? = costRegex.find(json)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }

/** [titles] is `items/names.json` produced by core/parser: asset key → display name, [cost] gives the price by asset key. */
internal class ItemDatabaseToItemMapper(private val titles: Map<String, String>, private val cost: (key: String) -> Int?) : (ItemDatabase) -> Item {

    override operator fun invoke(from: ItemDatabase): Item {
        val key = from.name.lowercase().replace(" ", "_")
        return Item(
            from.name,
            titles[key] ?: key.toTitle(),
            "file:///android_asset/items/$key/full.webp",
            from.type,
            from.viewedByUser,
            cost(key),
        )
    }

    private fun String.toTitle(): String = split('_').joinToString(" ") { word -> word.replaceFirstChar(Char::uppercaseChar) }
}
