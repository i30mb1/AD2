package n7.ad2.companion.engine

/** Cheaper things are bought without help. */
internal const val BIG_PRICE = 900
private const val BOOTS = "boots"

/** Everything [item] is built of, parts of parts too, without recipes. */
internal fun Catalog.pieces(item: Item): Set<String> =
    item.parts.flatMapTo(mutableSetOf()) { part -> item(part)?.let(::pieces).orEmpty() + part }

/** Chooses from the recommended items of a hero the ones that still make sense. */
internal class Candidates(private val catalog: Catalog) {

    /** Things the player had, sold ones too, and everything they were built of. */
    private val had = mutableSetOf<String>()

    fun of(hero: Hero, owned: Map<String, Int>, state: GsiHero, clock: Int, isTurbo: Boolean): List<Item> {
        owned.keys.forEach { name -> if (had.add(name)) catalog.item(name)?.let { had += catalog.pieces(it) } }
        val boots = owned.keys.filter { it != BOOTS && isBoots(it) }
        return hero.recommended.distinct().mapNotNull(catalog::item).filter { item ->
            item.cost >= BIG_PRICE && item.valve !in had && when {
                item.valve == "ultimate_scepter" -> !state.hasScepter
                item.valve == "aghanims_shard" -> !state.hasShard && clock >= if (isTurbo) SHARD_TURBO else SHARD
                isBoots(item.valve) -> catalog.pieces(item).containsAll(boots)
                else -> true
            }
        }
    }

    private fun isBoots(valve: String) = catalog.item(valve)?.let { BOOTS in catalog.pieces(it) } == true

    private companion object {
        const val SHARD = 900
        const val SHARD_TURBO = 450
    }
}
