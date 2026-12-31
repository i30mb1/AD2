package n7.ad2.news.domain.internal

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.items.domain.model.PatchTarget

/** `patches/names.json` of core/parser: Valve writes the changes down by numbers. A picture and a page are only of what the app has files for. */
internal class PatchNames(readAsset: (path: String) -> String, private val hasAsset: (path: String) -> Boolean) {

    /** [target] is what a tap opens. */
    class Known(val name: String, val image: String?, val target: PatchTarget? = null)

    @Serializable
    private class Named(val name: String, val ru: String? = null, val file: String? = null) {
        fun name(language: String) = if (language == "ru") ru ?: name else name
    }

    @Serializable
    private class Names(val heroes: Map<Long, Named>, val items: Map<Long, Named>, val abilities: Map<Long, Named>)

    private val names = Json { ignoreUnknownKeys = true }.decodeFromString<Names>(readAsset("patches/names.json"))

    fun hero(id: Long, language: String): Known? = names.heroes[id]?.let { hero ->
        val page = hero.file ?: hero.name
        val image = picture("heroes/${folder(page)}/full.webp")
        Known(hero.name(language), image, PatchTarget.Hero(page).takeIf { image != null })
    }

    fun item(id: Long, language: String): Known? = names.items[id]?.let { item ->
        val key = folder(item.name)
        // an item that has left the game keeps its picture for the pages of the heroes, not its page
        Known(item.name(language), picture("items/$key/full.webp"), PatchTarget.Item(key).takeIf { hasAsset("items/$key/en/description.json") })
    }

    fun ability(id: Long, language: String): Known? = names.abilities[id]?.let { ability -> Known(ability.name(language), picture("images/abilities/${ability.file}.webp")) }

    private fun picture(path: String): String? = path.takeIf(hasAsset)

    /** "Arcane Blink" -> "arcane_blink", the names of the folders in the assets. */
    private fun folder(name: String): String = name.lowercase().replace(' ', '_')
}
