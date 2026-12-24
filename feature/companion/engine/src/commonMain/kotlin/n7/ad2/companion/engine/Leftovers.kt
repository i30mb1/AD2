package n7.ad2.companion.engine

/** Notices things that were paid for and do nothing: at the base, or in the backpack beside a free place. */
internal class Leftovers(private val catalog: Catalog) {

    private var lying: Forgotten? = null
    private var since = 0

    /**
     * @param isOwn things of allies are not for this player
     * @param time seconds of the game
     * @return what to tell the player about
     */
    fun update(items: Map<String, GsiItem>, isOwn: (GsiItem) -> Boolean, hero: Hero?, time: Int): Forgotten? {
        fun names(slots: List<String>) = slots.mapNotNull(items::get).filter(isOwn).mapNotNull { it.name?.removePrefix(ITEM) }
        val hasPlace = items.isFree(HERO_SLOTS)
        val found = when {
            hasPlace && names(BACKPACK).any { catalog.isFinished(it, hero) } ->
                names(BACKPACK).filter { catalog.isFinished(it, hero) }.mapNotNull(catalog::item).maxBy(Item::cost).let { Forgotten(it, isInBackpack = true) }
            // there is no room for it, the player knows
            hasPlace || items.isFree(BACKPACK) -> atBase(names(STASH))
            else -> null
        }
        if (found != lying) since = time
        lying = found
        return found?.takeIf { time - since >= if (it.isInBackpack) MOVED else BROUGHT }
    }

    private fun atBase(names: List<String>): Forgotten? = names.mapNotNull { name ->
        val isRecipe = name.startsWith(RECIPE)
        catalog.item(name.removePrefix(RECIPE))?.let { Forgotten(it, isInBackpack = false, isRecipe) to if (isRecipe) it.recipeCost else it.cost }
    }.maxByOrNull { (_, cost) -> cost }?.takeIf { (_, cost) -> cost >= WORTH }?.first

    private fun Map<String, GsiItem>.isFree(slots: List<String>) = slots.any { get(it)?.name == EMPTY }

    private companion object {
        val HERO_SLOTS = (0..5).map { "slot$it" }
        val BACKPACK = (6..8).map { "slot$it" }
        val STASH = (0..5).map { "stash$it" }

        /** Seconds: a courier that was called at once is here by then. */
        const val BROUGHT = 45
        const val MOVED = 10
        const val WORTH = 400
    }
}
