package n7.ad2.companion.engine

import kotlinx.serialization.Serializable

/** What the app knows about items and heroes, by the names Dota sends them with. */
interface Catalog {

    /** [valve] is the name from a packet without the "item_" prefix: "black_king_bar", "recipe_black_king_bar" is not an item here. */
    fun item(valve: String): Item?

    /** [valve] is the name from a packet with its prefix: "npc_dota_hero_legion_commander". */
    fun hero(valve: String): Hero?

    /** [id] is the number of the hero in the game, OpenDota writes it instead of the name. */
    fun hero(id: Int): Hero?

    /** Everything that can be picked as a goal by hand, by name. */
    val goals: List<Item>

    /** What can be crafted for free of the stones of the jungle, the best is the last. */
    val neutrals: List<NeutralTier>

    /** Item -> heroes it is bought against -> how many times more often than usual, only where the difference is sure. */
    val against: Map<String, Map<String, Float>>
}

/** @property start seconds of the match */
@Serializable
data class NeutralTier(val start: Int, val items: Set<String>)

/**
 * @property key folder of the item in the assets of the app, null when the app has no such item and therefore no picture
 * @property cost full price in the shop, the recipe included
 * @property parts Valve names of the parts in the order of the game files, repeated when two are needed; without the recipe
 * @property recipeCost 0 when the item has no recipe
 * @property recipe its name in packets: the next levels of Dagon and of Boots of Travel are made with the recipe of the first one
 */
data class Item(
    val valve: String,
    val key: String?,
    val name: String,
    val cost: Int,
    val parts: List<String>,
    val recipeCost: Int,
    val isSecretShop: Boolean,
    val recipe: String = RECIPE + valve,
)

/**
 * @property key folder of the hero in the assets of the app
 * @property art where the face is on the Valve render of the hero
 * @property skills null when nobody plays the hero
 * @property start Valve names of what to buy before the horn, as many times as needed
 * @property ultimate null when there is nothing to wait for: it is passive or is ready again in a moment
 */
data class Hero(
    val valve: String,
    val key: String,
    val name: String,
    val builds: Builds,
    val art: HeroArt,
    val skills: SkillBuild? = null,
    val start: List<String> = emptyList(),
    val ultimate: Ultimate? = null,
) {
    /** Valve names of everything that is built on the hero. */
    val items: Set<String> get() = builds.items
}

/** @property cooldown seconds for every level of it */
@Serializable
data class Ultimate(val name: String, val cooldown: List<Int>)

/** Middle of the face as a share of the square render, 0..1 from its left top corner, and the height of the head as a share of it. */
data class HeroArt(val faceX: Float, val faceY: Float, val headHeight: Float)
