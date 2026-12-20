package n7.ad2.companion.engine

/** Notices things that were paid for and do nothing: at the base, or in the backpack beside a free place. */
internal class Leftovers(private val catalog: Catalog) {

    private var lying: Forgotten? = null
    private var since = 0

    /**
     * @param time seconds of the game
     * @return what to tell the player about
     */
    fun update(items: Map<String, GsiItem>, hero: Hero?, time: Int): Forgotten? {
        val found = inBackpack(items, hero) ?: atBase(items)
        if (found != lying) since = time
        lying = found
        return found?.takeIf { time - since >= if (it.isInBackpack) MOVED else BROUGHT }
    }

    private fun inBackpack(items: Map<String, GsiItem>, hero: Hero?): Forgotten? {
        if (!items.isFree(HERO_SLOTS)) return null
        return items.things(BACKPACK).filter { catalog.isFinished(it.valve, hero) }.maxByOrNull(Item::cost)?.let { Forgotten(it, isInBackpack = true) }
    }

    private fun atBase(items: Map<String, GsiItem>): Forgotten? {
        // there is no room for it, the player knows
        if (!items.isFree(HERO_SLOTS) && !items.isFree(BACKPACK)) return null
        return items.things(STASH).maxByOrNull(Item::cost)?.takeIf { it.cost >= WORTH }?.let { Forgotten(it, isInBackpack = false) }
    }

    private fun Map<String, GsiItem>.isFree(slots: List<String>) = slots.any { get(it)?.name == EMPTY }

    private fun Map<String, GsiItem>.things(slots: List<String>) = slots.mapNotNull { slot -> get(slot)?.name?.removePrefix(ITEM)?.let(catalog::item) }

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
