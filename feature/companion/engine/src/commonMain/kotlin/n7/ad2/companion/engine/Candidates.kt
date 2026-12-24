package n7.ad2.companion.engine

/** Cheaper things are bought without help. */
internal const val BIG_PRICE = 900
internal const val BOOTS = "boots"

/** So many items are worth showing, the rest was bought by somebody once. */
internal const val USUAL = 12

/** Everything [item] is built of, parts of parts too, without recipes. */
internal fun Catalog.pieces(item: Item): Set<String> =
    item.parts.flatMapTo(mutableSetOf()) { part -> item(part)?.let(::pieces).orEmpty() + part }

/** Boots that are built of the plain ones. */
internal fun Catalog.isBoots(item: Item): Boolean = BOOTS in pieces(item)

/** What the player makes with this recipe: the next level when the one before it is there. */
internal fun Catalog.madeWith(recipe: String, owned: Map<String, Int>): Item? {
    val first = recipe.removePrefix(RECIPE)
    return (LAST_LEVEL downTo 2).mapNotNull { item("${first}_$it") }.firstOrNull { it.recipe == recipe && it.parts.any(owned::containsKey) } ?: item(first)
}

private const val LAST_LEVEL = 5

/** Bought for itself, not as a part of something. */
internal fun Catalog.isFinished(valve: String, hero: Hero?): Boolean =
    item(valve)?.let { it.cost >= BIG_PRICE && (it.parts.isNotEmpty() || valve in hero?.items.orEmpty()) } == true

/** Chooses what still makes sense on a hero, the best is the first. */
internal class Candidates(private val catalog: Catalog) {

    /** Things the player had, sold ones too. */
    private val had = mutableSetOf<String>()

    /** Finished items only: a part may go into many things. */
    private val bought = mutableSetOf<String>()
    private val votes = BuildVotes(catalog)

    fun of(hero: Hero, owned: Map<String, Int>, state: GsiHero, clock: Int, isTurbo: Boolean, enemies: Set<String> = emptySet()): List<Item> {
        had += owned.keys
        val known = had + had.mapNotNull(catalog::item).flatMap(catalog::pieces)
        owned.keys.filterTo(bought) { catalog.isFinished(it, hero) }
        val boots = owned.keys.filter { it != BOOTS && isBoots(it) }
        val fitting = hero.items.mapNotNull(catalog::item).filter { item ->
            item.cost >= BIG_PRICE && when {
                item.valve == "ultimate_scepter" -> !state.hasScepter
                // it goes into the hero at once and takes the scepter with it
                item.valve == "ultimate_scepter_2" -> !state.hasScepter || "ultimate_scepter" in owned
                item.valve == "aghanims_shard" -> !state.hasShard && clock >= if (isTurbo) SHARD_TURBO else SHARD
                isBoots(item.valve) -> catalog.pieces(item).containsAll(boots)
                else -> true
            }
        }
        val isNew = fitting.any { it.valve !in known && isBoots(it.valve) }
        // the old boots are sold and plain ones are bought: they will be built into something again
        val areBootsAgain = BOOTS in owned && boots.isEmpty() && !isNew
        val wanted = fitting.map(Item::valve).filter { it !in known || areBootsAgain && isBoots(it) }.toSet()
        val inside = listOfNotNull("ultimate_scepter".takeIf { state.hasScepter }, "aghanims_shard".takeIf { state.hasShard })
        return votes.order(hero.builds, bought + inside, enemies, wanted::contains).mapNotNull(catalog::item)
    }

    /** A mistake in the shop is not a purchase. */
    fun forget(undone: Set<String>) {
        had -= undone
        bought -= undone
    }

    private fun isBoots(valve: String) = catalog.item(valve)?.let(catalog::isBoots) == true

    private companion object {
        const val SHARD = 900
        const val SHARD_TURBO = 450
    }
}
