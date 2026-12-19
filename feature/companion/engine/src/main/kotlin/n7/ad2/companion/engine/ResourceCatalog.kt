package n7.ad2.companion.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the files made by feature/companion/tools/build_catalog.py, each one when it is needed for the first time. */
class ResourceCatalog : Catalog {

    private val items: Map<String, Item> by lazy {
        Json.decodeFromString<List<ItemRow>>(read("items")).associate { it.valve to it.toItem() }
    }
    private val heroes: Map<String, Hero> by lazy {
        Json.decodeFromString<List<HeroRow>>(read("heroes")).associate { it.valve to it.toHero() }
    }

    /** All the levels of Dagon have one name, the first one stands for them. */
    override val goals: List<Item> by lazy {
        items.values
            .filter { it.key != null && (it.parts.isNotEmpty() || it.cost >= EXPENSIVE) }
            .sortedWith(compareBy(Item::name, Item::cost))
            .distinctBy(Item::name)
    }

    override fun item(valve: String): Item? = items[valve]

    override fun hero(valve: String): Hero? = heroes[valve]

    private fun read(name: String): String =
        requireNotNull(ResourceCatalog::class.java.getResourceAsStream("/companion/$name.json")).bufferedReader().use { it.readText() }

    private companion object {
        const val EXPENSIVE = 900
    }
}

@Serializable
private class ItemRow(
    val valve: String,
    val key: String?,
    val name: String,
    val cost: Int,
    val parts: List<String>,
    val recipeCost: Int,
    val isSecretShop: Boolean,
) {
    fun toItem() = Item(valve, key, name, cost, parts, recipeCost, isSecretShop)
}

@Serializable
private class HeroRow(val valve: String, val key: String, val name: String, val recommended: List<String>, val art: ArtRow) {
    fun toHero() = Hero(valve, key, name, recommended, HeroArt(art.faceX, art.faceY, art.headHeight))
}

@Serializable
private class ArtRow(val faceX: Float, val faceY: Float, val headHeight: Float)
