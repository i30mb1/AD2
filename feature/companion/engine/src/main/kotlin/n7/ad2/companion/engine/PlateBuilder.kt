package n7.ad2.companion.engine

/** Chooses what to buy next on the way to the goal. */
internal class PlateBuilder(private val catalog: Catalog) {

    enum class SecretShop {
        /** The hero is at it, or it does not matter as in Turbo. */
        HERE,

        /** The hero can walk to it. */
        FAR,

        /** Dead or at the fountain: ordinary things first. */
        LAST,
    }

    /**
     * Something to pay for. A part that is built of parts gives a purchase for itself and for everything missing inside it.
     *
     * @property index the place in the chain of the goal
     * @property item null for a recipe
     * @property cost without what is already bought
     */
    private class Purchase(val index: Int, val item: Item?, val cost: Int, val isSecret: Boolean)

    /** @param shown the plate on the screen: its part stays there until it is bought or something dearer can be */
    fun build(goal: Item, owned: Map<String, Int>, gold: Int, shop: SecretShop, shown: Plate.Goal?): Plate.Goal {
        val left = owned.toMutableMap()
        val parts = goal.chain()
        val ticks = parts.map { left.take(it.item?.valve ?: goal.recipe) && it.item != goal }
        val chain = parts.zip(ticks) { part, isOwned -> part.copy(isOwned = isOwned) }
        val purchases = chain.withIndex().filterNot { it.value.isOwned }.map { (index, part) -> purchases(index, part.item, part.cost, left) }
        val missing = purchases.map { it.first() }
        val whole = Purchase(missing.firstOrNull()?.index ?: 0, goal, missing.sumOf(Purchase::cost), missing.any(Purchase::isSecret))

        val ordinary = purchases.flatten().filterNot(Purchase::isSecret)
        val isOrdinaryFirst = shop == SecretShop.LAST && whole.isSecret && ordinary.isNotEmpty()
        // everything may be bought while the gold is below zero: it goes to the buyback
        val next = if ((purchases.isEmpty() || gold >= whole.cost) && !isOrdinaryFirst) whole else choose(if (isOrdinaryFirst) ordinary else purchases.flatten(), gold, shown?.takeIf { it.item == goal })

        val missingGold = if (missing.isEmpty()) 0 else maxOf(0, next.cost - gold)
        val isSecret = next.isSecret && shop != SecretShop.HERE
        return Plate.Goal(
            item = goal,
            parts = chain,
            next = next.index,
            buy = next.item,
            missingGold = missingGold,
            progress = if (missingGold == 0) 1f else maxOf(0, gold).toFloat() / next.cost,
            isSecretShop = isSecret,
            isReady = missingGold == 0 && !isSecret && missing.isNotEmpty(),
        )
    }

    private fun choose(options: List<Purchase>, gold: Int, shown: Plate.Goal?): Purchase {
        val best = options.filter { it.cost <= gold }.maxByOrNull(Purchase::cost)
        val current = shown?.let { plate -> options.firstOrNull { it.index == plate.next && it.item == plate.buy } }
        return if (current != null && (best == null || best.cost <= current.cost)) current else best ?: options.minBy(Purchase::cost)
    }

    /** An item without parts, or with a part of an unknown price, is a chain of itself. */
    private fun Item.chain(): List<Part> {
        val known = parts.mapNotNull(catalog::item)
        if (known.isEmpty() || known.size < parts.size) return listOf(Part(this, cost, false))
        return known.map { Part(it, it.cost, false) } + listOfNotNull(Part(null, recipeCost, false).takeIf { recipeCost > 0 })
    }

    /** The first one is for the whole of [item], things from [left] that go into it are taken. */
    private fun purchases(index: Int, item: Item?, cost: Int, left: MutableMap<String, Int>): List<Purchase> {
        val chain = item?.chain().orEmpty()
        if (item == null || chain.singleOrNull()?.item == item) return listOf(Purchase(index, item, cost, item?.isSecretShop == true))
        val inside = chain.filterNot { left.take(it.item?.valve ?: item.recipe) }.map { purchases(index, it.item, it.cost, left) }
        val missing = inside.map { it.first() }
        return listOf(Purchase(index, item, missing.sumOf(Purchase::cost), missing.any(Purchase::isSecret))) + inside.flatten()
    }

    private fun MutableMap<String, Int>.take(name: String): Boolean {
        val count = getOrDefault(name, 0)
        if (count > 0) put(name, count - 1)
        return count > 0
    }
}
