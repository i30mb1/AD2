package n7.ad2.catalog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Check both languages before committing either one, including links across the two archives. */
internal fun validateCatalog(snapshot: Snapshot) {
    fun read(path: String) = Json.parseToJsonElement(snapshot.data.resolve(path).readText())
    fun checkImage(path: String) = require(safePath(path) && snapshot.images.resolve(path).isFile) { "Missing $path" }
    for (group in listOf("heroes", "items")) {
        val keys = mutableSetOf<String>()
        val rows = read("$group/list.json").jsonArray
        require(rows.isNotEmpty())
        for (row in rows) {
            val name = row.jsonObject.getValue("name").jsonPrimitive.content
            val key = if (group == "items") name else name.lowercase().replace(" ", "_")
            require(key.isNotBlank() && '/' !in key && keys.add(key))
            val category = if (group == "items") "type" else "attribute"
            require(row.jsonObject.getValue(category).jsonPrimitive.content.isNotBlank())
            checkImage("$group/$key/full.webp")
            for (lang in listOf("ru", "en")) {
                val description = read("$group/$key/$lang/description.json").jsonObject
                require(description.getValue("name").jsonPrimitive.content.isNotBlank())
                if (group == "heroes") {
                    require(description.getValue("schema").jsonPrimitive.int == 3)
                    val abilities = description.getValue("abilities").jsonArray
                    require(abilities.isNotEmpty())
                    for (ability in abilities) {
                        ability.jsonObject["image"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }?.let(::checkImage)
                    }
                }
            }
        }
        if (group == "items") require(keys == read("items/names.json").jsonObject.keys)
    }
}
