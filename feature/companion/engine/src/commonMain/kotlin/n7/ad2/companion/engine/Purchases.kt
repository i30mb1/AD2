package n7.ad2.companion.engine

internal const val ITEM = "item_"
internal const val RECIPE = "recipe_"
internal const val EMPTY = "empty"

/** What the shop takes for a thing of [Purchases.update], 0 when it is not known. */
internal fun Catalog.price(name: String): Int = if (name.startsWith(RECIPE)) {
    item(name.removePrefix(RECIPE))?.recipeCost ?: 0
} else {
    item(name)?.cost ?: 0
}

/** Keeps what the player has bought: on the hero, in the stash and, unseen, with the courier. */
internal class Purchases(private val catalog: Catalog) {

    private class Carried(val name: String, val since: Long)

    private var owner: Int? = null
    private var seen = emptyList<String>()
    private var carried = emptyList<Carried>()
    private var gold = 0
    private val arrivedAt = mutableMapOf<String, Long>()

    /** Given back for the whole price since the last packet: the shop allows it for 10 seconds. */
    var undone = emptySet<String>()
        private set

    /**
     * @param hasScepter the hero has it in a slot or inside
     * @param isKept things out of sight are not forgotten: the bear of Lone Druid has them
     * @return how many of each thing there are, by the names without "item_"; a recipe is "recipe_" and the name of its item
     */
    fun update(items: Map<String, GsiItem>, gold: Int, isKept: Boolean, now: Long, hasScepter: Boolean = false): Map<String, Int> {
        owner = owner ?: items["teleport0"]?.purchaser
        val present = PLACES.mapNotNull { items[it] }
            .filter(::isOwn)
            .mapNotNull { it.name?.removePrefix(ITEM) }
            .filter { it != EMPTY }
        val lost = seen.toMutableList().apply { present.forEach { remove(it) } }
        val known = carried.toMutableList()
        present.toMutableList().apply { seen.forEach { remove(it) } }.forEach { arrived ->
            arrivedAt[arrived] = now
            if (!known.removeFirst(arrived)) {
                catalog.item(arrived)?.let { built -> takeParts(built) { lost.remove(it) || known.removeFirst(it) } }
            }
        }
        var income = gold - this.gold
        val undone = mutableSetOf<String>()
        lost.sortedByDescending(::price).forEach { name ->
            val price = price(name)
            when {
                gold >= GOLD_LIMIT -> if (now - (arrivedAt[name] ?: 0) <= UNDO) undone += name
                price == 0 || income < price * REFUND -> known += Carried(name, now)
                income >= price * WHOLE -> {
                    undone += name
                    income -= price
                }

                else -> income -= (price * REFUND).toInt()
            }
        }
        // the blessing is inside the hero with both of its parts, no courier has them
        if (hasScepter && SCEPTER !in present) known.removeAll { it.name == SCEPTER || it.name == BLESSING_RECIPE }
        this.undone = undone
        carried = known.filter { isKept || now - it.since < DELIVERY }
        seen = present
        this.gold = gold
        return (present + carried.map(Carried::name)).groupingBy { it }.eachCount()
    }

    fun isOwn(item: GsiItem): Boolean = item.purchaser == null || owner == null || item.purchaser == owner

    private fun takeParts(item: Item, take: (String) -> Boolean) {
        take(item.recipe)
        item.parts.forEach { part -> if (!take(part)) catalog.item(part)?.let { takeParts(it, take) } }
    }

    private fun MutableList<Carried>.removeFirst(name: String): Boolean {
        val index = indexOfFirst { it.name == name }
        if (index >= 0) removeAt(index)
        return index >= 0
    }

    private fun price(name: String): Int = catalog.price(name)

    private companion object {
        val PLACES = (0..8).map { "slot$it" } + (0..5).map { "stash$it" }
        const val SCEPTER = "ultimate_scepter"
        const val BLESSING_RECIPE = "recipe_ultimate_scepter_2"
        const val DELIVERY = 180_000L

        /** The shop gives back a half, some gold may be lost in the same moment. */
        const val REFUND = .45f
        const val WHOLE = .95f

        /** The shop takes a thing back for the whole price only that long. */
        const val UNDO = 10_000L

        /** There is never more, so nothing is seen of a sale. "Demo Hero" gives that much. */
        const val GOLD_LIMIT = 99_999
    }
}
