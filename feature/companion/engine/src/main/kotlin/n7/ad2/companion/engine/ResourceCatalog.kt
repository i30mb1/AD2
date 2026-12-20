package n7.ad2.companion.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the files made by build_catalog.py, build_skills.py and build_starts.py of feature/companion/tools, each one when it is needed for the first time. */
class ResourceCatalog : Catalog {

    private val items: Map<String, Item> by lazy {
        Json.decodeFromString<List<ItemRow>>(read("items")).associate { it.valve to it.toItem() }
    }
    private val heroes: Map<String, Hero> by lazy {
        val skills = Json.decodeFromString<Map<String, SkillsRow>>(read("skills"))
        val starts = Json.decodeFromString<Map<String, List<String>>>(read("starts"))
        Json.decodeFromString<List<HeroRow>>(read("heroes")).associate { it.valve to it.toHero(skills[it.valve], starts[it.valve].orEmpty()) }
    }

    /** All the levels of Dagon have one name, the first one stands for them. */
    override val goals: List<Item> by lazy {
        items.values
            .filter { it.key != null && (it.parts.isNotEmpty() || it.cost >= EXPENSIVE) }
            .sortedWith(compareBy(Item::name, Item::cost))
            .distinctBy(Item::name)
    }

    override val neutrals: List<NeutralTier> by lazy { Json.decodeFromString(read("neutrals")) }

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
    fun toHero(skills: SkillsRow?, start: List<String>) =
        Hero(valve, key, name, recommended, HeroArt(art.faceX, art.faceY, art.headHeight), skills?.toBuild(), start)
}

@Serializable
private class SkillsRow(
    val names: Map<String, String>,
    val keys: Map<String, Char>,
    val ultimate: String?,
    val ultimateLevels: List<Int>,
    val extraPoints: List<Int>,
    val steps: List<String>,
) {
    fun toBuild() = SkillBuild(steps, names, ultimate, keys, ultimateLevels, extraPoints)
}

@Serializable
private class ArtRow(val faceX: Float, val faceY: Float, val headHeight: Float)
