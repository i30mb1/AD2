package n7.ad2.companion.engine

/** Cheaper things are bought without help. */
internal const val BIG_PRICE = 900
internal const val BOOTS = "boots"

/** Everything [item] is built of, parts of parts too, without recipes. */
internal fun Catalog.pieces(item: Item): Set<String> =
    item.parts.flatMapTo(mutableSetOf()) { part -> item(part)?.let(::pieces).orEmpty() + part }

/** Boots that are built of the plain ones. */
internal fun Catalog.isBoots(item: Item): Boolean = BOOTS in pieces(item)

/** Chooses from the recommended items of a hero the ones that still make sense. */
internal class Candidates(private val catalog: Catalog) {

    /** Things the player had, sold ones too, and everything they were built of. */
    private val had = mutableSetOf<String>()

    fun of(hero: Hero, owned: Map<String, Int>, state: GsiHero, clock: Int, isTurbo: Boolean): List<Item> {
        owned.keys.forEach { name -> if (had.add(name)) catalog.item(name)?.let { had += catalog.pieces(it) } }
        val boots = owned.keys.filter { it != BOOTS && isBoots(it) }
        val fitting = hero.recommended.distinct().mapNotNull(catalog::item).filter { item ->
            item.cost >= BIG_PRICE && when {
                item.valve == "ultimate_scepter" -> !state.hasScepter
                item.valve == "aghanims_shard" -> !state.hasShard && clock >= if (isTurbo) SHARD_TURBO else SHARD
                isBoots(item.valve) -> catalog.pieces(item).containsAll(boots)
                else -> true
            }
        }
        val isNew = fitting.any { it.valve !in had && isBoots(it.valve) }
        // the old boots are sold and plain ones are bought: they will be built into something again
        val areBootsAgain = BOOTS in owned && boots.isEmpty() && !isNew
        return fitting.filter { it.valve !in had || areBootsAgain && isBoots(it.valve) }
    }

    /** A mistake in the shop is not a purchase. */
    fun forget(undone: Set<String>) {
        had -= undone
    }

    private fun isBoots(valve: String) = catalog.item(valve)?.let(catalog::isBoots) == true

    private companion object {
        const val SHARD = 900
        const val SHARD_TURBO = 450
    }
}
