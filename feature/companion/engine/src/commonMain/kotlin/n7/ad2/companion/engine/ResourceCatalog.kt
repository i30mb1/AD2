package n7.ad2.companion.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the files made by build_catalog.py, build_builds.py, build_skills.py and build_starts.py of feature/companion/tools, each one when it is needed for the first time. */
class ResourceCatalog : Catalog {

    private val items: Map<String, Item> by lazy {
        Json.decodeFromString<List<ItemRow>>(readResource("items")).associate { it.valve to it.toItem() }
    }
    private val heroes: Map<String, Hero> by lazy {
        val skills = Json.decodeFromString<Map<String, SkillsRow>>(readResource("skills"))
        val starts = Json.decodeFromString<Map<String, List<String>>>(readResource("starts"))
        heroRows.associate { it.valve to it.toHero(builds.of(it.valve), skills[it.valve], starts[it.valve].orEmpty()) }
    }
    private val heroRows: List<HeroRow> by lazy { Json.decodeFromString(readResource("heroes")) }
    private val names: Map<Int, String> by lazy { heroRows.associate { it.id to it.valve } }
    private val builds: BuildsFile by lazy { Json.decodeFromString(readResource("builds")) }

    /** All the levels of Dagon have one name, the first one stands for them. */
    override val goals: List<Item> by lazy {
        items.values
            .filter { it.key != null && (it.parts.isNotEmpty() || it.cost >= EXPENSIVE) }
            .sortedWith(compareBy(Item::name, Item::cost))
            .distinctBy(Item::name)
    }

    override val neutrals: List<NeutralTier> by lazy { Json.decodeFromString(readResource("neutrals")) }

    override val against: Map<String, Map<String, Float>> get() = builds.against

    override fun item(valve: String): Item? = items[valve]

    override fun hero(valve: String): Hero? = heroes[valve]

    override fun hero(id: Int): Hero? = names[id]?.let(heroes::get)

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
    val recipe: String? = null,
) {
    fun toItem() = Item(valve, key, name, cost, parts, recipeCost, isSecretShop, recipe ?: (RECIPE + valve))
}

@Serializable
private class HeroRow(val valve: String, val id: Int, val key: String, val name: String, val art: ArtRow, val ultimate: Ultimate?) {
    fun toHero(builds: Builds, skills: SkillsRow?, start: List<String>) =
        Hero(valve, key, name, builds, HeroArt(art.faceX, art.faceY, art.headHeight), skills?.toBuild(), start, ultimate)
}

/** @property items what the letters of the builds mean; a hero has its fresh builds and the older ones */
@Serializable
private class BuildsFile(
    val items: Map<Char, String>,
    val heroes: Map<String, List<List<String>>>,
    val minutes: Map<String, Map<Char, Int>>,
    val against: Map<String, Map<String, Float>>,
) {
    fun of(valve: String): Builds {
        val (now, before) = heroes.getValue(valve).map { builds -> builds.map { build -> build.map(items::getValue) } }
        return Builds(now, before, minutes.getValue(valve).mapKeys { (letter, _) -> items.getValue(letter) })
    }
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
