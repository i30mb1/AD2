package n7.ad2.companion.engine

/**
 * Knows what the player builds. The last recipe is stronger than a pick by hand, the pick is stronger than a bought part,
 * and without all of them it is the first candidate.
 */
internal class GoalChooser(private val catalog: Catalog) {

    /**
     * @property candidates the best is the first, the rare ones are after [USUAL]
     * @property owned names of things and how many of them
     * @property isStarted the horn was there
     * @property isAtRest dead or at the fountain, the player has time for a question
     * @property hasScepter in a slot or already inside the hero, as [hasShard]
     * @property undone things that were given back to the shop a moment after they were bought
     */
    class Facts(
        val hero: Hero?,
        val candidates: List<Item>,
        val owned: Map<String, Int>,
        val isStarted: Boolean,
        val isAtRest: Boolean,
        val hasScepter: Boolean,
        val hasShard: Boolean,
        val undone: Set<String>,
    )

    /** @property had how many of them there were at the moment of the pick */
    class Pick(val item: Item, val had: Int)

    private class Asked(val part: String, val since: Long)

    private class Bought(val item: Item, val isByHand: Boolean)

    val goal: Item? get() = byRecipe.lastOrNull() ?: byHand?.item ?: byPart ?: first

    private var byRecipe = emptyList<Item>()
    var byHand: Pick? = null
        private set
    private var byPart: Item? = null
    private var first: Item? = null

    private var hero: Hero? = null
    private var owned = emptyMap<String, Int>()

    /** When every one of the things came, the oldest is the first. */
    private var since = emptyMap<String, List<Long>>()

    /** Parts that said their word already and how many of them: one more is news. */
    private var settled = emptyMap<String, Int>()
    private var answered = emptyMap<String, Int>()
    private var bought: Bought? = null
    private var question: Asked? = null
    private var hasBoots = false

    fun pick(item: Item) {
        byHand = Pick(item, count(item, owned))
        byRecipe = emptyList()
        byPart = null
        question?.let { answered += it.part to (owned[it.part] ?: 0) }
        question = null
        settled = owned
    }

    /** Goes on with a pick made before the phone was away. */
    fun restore(item: Item, had: Int) {
        byHand = Pick(item, had)
    }

    /** @return the question to show now */
    fun update(facts: Facts, now: Long): Plate.Question? {
        val recipes = (facts.owned.keys - owned.keys).filter { it.startsWith(RECIPE) }.mapNotNull { catalog.madeWith(it, facts.owned) }.filter { it.cost >= BIG_PRICE }
        val last = goal?.let { Bought(it, isByHand = byRecipe.isEmpty() && byHand != null) }
        val had = last?.let { count(it.item, owned) } ?: 0
        val isNewBought = (facts.owned.keys - owned.keys).any { catalog.isFinished(it, facts.hero) }
        owned = facts.owned
        since = owned.mapValues { (name, count) -> since[name].orEmpty().take(count).let { known -> known + List(count - known.size) { now } } }
        settled = settled.filterKeys(owned::containsKey).mapValues { (name, count) -> minOf(count, owned.getValue(name)) }
        if (hero?.valve != facts.hero?.valve) first = null
        hero = facts.hero

        byRecipe = byRecipe.filter { it.recipe in owned } + recipes
        byHand = byHand?.takeIf { count(it.item, owned) <= it.had && !facts.isEaten(it.item) }
        if (byPart != null && !isGoing(byPart, facts.candidates)) {
            byPart = null
            settled = emptyMap()
        }
        first = first?.takeIf { if (isNewBought) isGoing(it, facts.candidates) else it in facts.candidates } ?: facts.candidates.firstOrNull()
        if (last != null && count(last.item, owned) > had) bought = last
        if (byHand == null) takeBack(facts.undone)
        if (byHand != null) return null
        turnToBoots(facts.candidates)
        if (!facts.isStarted) return Plate.Question(facts.candidates.take(OPTIONS), null).takeIf { byRecipe.isEmpty() && it.options.size > 1 }
        return weighParts(facts, now)
    }

    /** Plain boots are cheap, but nobody buys them for themselves. A goal that is begun goes first. */
    private fun turnToBoots(candidates: List<Item>) {
        val isBought = BOOTS in owned && !hasBoots
        hasBoots = BOOTS in owned
        if (isBought && goal?.let(::isBegun) != true) byPart = candidates.firstOrNull(catalog::isBoots)
    }

    /** The goal that was bought by mistake and given back is the goal again. */
    private fun takeBack(undone: Set<String>) {
        val mistake = bought?.takeIf { it.item.valve in undone } ?: return
        bought = null
        if (mistake.isByHand) {
            byHand = Pick(mistake.item, count(mistake.item, owned))
        } else {
            byPart = null
            first = mistake.item
        }
    }

    /** The candidate with the most gold in its parts is what the player builds. */
    private fun weighParts(facts: Facts, now: Long): Plate.Question? {
        val parts = since.mapValues { (_, times) -> times.count { now - it >= LIES } }
            .filter { (name, count) -> count > 0 && price(name) > LANE_PRICE && name !in hero?.items.orEmpty() }
        val worth = facts.candidates.associateWith { worth(it, parts) }
        val best = worth.values.maxOrNull() ?: 0
        val leaders = worth.filterValues { it == best }.keys
        val usual = facts.candidates.take(USUAL).filter(leaders::contains).ifEmpty { leaders }
        // an item and the one it grows into have the same parts
        val options = usual.filter { item -> catalog.pieces(item).let { pieces -> usual.none { it.valve in pieces } } }
        val news = parts.filter { (name, count) -> count > maxOf(settled[name] ?: 0, answered[name] ?: 0) && options.any { name in catalog.pieces(it) } }.keys
        if (best < BIG_PRICE || worth[byPart ?: first] == best || news.isEmpty()) {
            question = null
            return null
        }
        if (options.size == 1) return turnTo(options.first())

        val part = news.maxBy(::price)
        val asked = question?.takeIf { it.part == part } ?: Asked(part, now).takeIf { facts.isAtRest }
        question = asked
        if (asked != null && now - asked.since >= ANSWER) {
            answered += part to parts.getValue(part)
            return turnTo(options.first())
        }
        return Plate.Question(options.take(OPTIONS), catalog.item(part)).takeIf { facts.isAtRest }
    }

    /** The price of everything from [parts] that goes into [item]. */
    private fun worth(item: Item, parts: Map<String, Int>): Int {
        val left = parts.toMutableMap()
        fun Item.worth(): Int = this.parts.sumOf { part ->
            val rest = (left[part] ?: 0) - 1
            left[part] = rest
            if (rest >= 0) price(part) else catalog.item(part)?.worth() ?: 0
        }
        return item.worth()
    }

    private fun price(valve: String) = catalog.item(valve)?.cost ?: 0

    private fun turnTo(item: Item): Plate.Question? {
        byPart = item
        question = null
        settled = owned
        return null
    }

    /** These go into the hero at once and are never seen in a slot. */
    private fun Facts.isEaten(item: Item) = when (item.valve) {
        "aghanims_shard" -> hasShard
        "ultimate_scepter_2" -> hasScepter && "ultimate_scepter" !in owned
        else -> false
    }

    private fun isGoing(item: Item?, candidates: List<Item>) = item in candidates && isBegun(item!!)

    private fun isBegun(item: Item) = item.recipe in owned || catalog.pieces(item).any { it in owned && price(it) > LANE_PRICE }

    /** An item built further counts too: there is a dagger inside Swift Blink. */
    private fun count(item: Item, owned: Map<String, Int>): Int =
        owned.entries.sumOf { (name, amount) -> if (name == item.valve || catalog.item(name)?.let { item.valve in catalog.pieces(it) } == true) amount else 0 }

    private companion object {
        const val OPTIONS = 3
        const val LIES = 10_000L
        const val ANSWER = 20_000L

        /** Branches, circlets and rings of the first minutes go into many things and say nothing. */
        const val LANE_PRICE = 200
    }
}
