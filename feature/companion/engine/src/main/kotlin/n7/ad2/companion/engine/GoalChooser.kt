package n7.ad2.companion.engine

/**
 * Knows what the player builds. The last recipe is stronger than a pick by hand, the pick is stronger than a bought part,
 * and without all of them it is the first candidate.
 */
internal class GoalChooser(private val catalog: Catalog) {

    /**
     * @property owned names of things and how many of them
     * @property isStarted the horn was there
     * @property isAtRest dead or at the fountain, the player has time for a question
     * @property hasScepter in a slot or already inside the hero, as [hasShard]
     */
    class Facts(
        val hero: Hero?,
        val candidates: List<Item>,
        val owned: Map<String, Int>,
        val isStarted: Boolean,
        val isAtRest: Boolean,
        val hasScepter: Boolean,
        val hasShard: Boolean,
    )

    /** @property had how many of them there were at the moment of the pick */
    class Pick(val item: Item, val had: Int)

    private class Asked(val part: String, val since: Long)

    val goal: Item? get() = byRecipe.lastOrNull() ?: byHand?.item ?: byPart ?: first

    private var byRecipe = emptyList<Item>()
    var byHand: Pick? = null
        private set
    private var byPart: Item? = null
    private var first: Item? = null

    private var hero: Hero? = null
    private var owned = emptyMap<String, Int>()
    private var since = emptyMap<String, Long>()

    /** Parts that said their word already. */
    private var settled = emptySet<String>()
    private var answered = emptySet<String>()
    private var question: Asked? = null
    private var hasBoots = false

    fun pick(item: Item) {
        byHand = Pick(item, count(item, owned))
        byRecipe = emptyList()
        byPart = null
        question?.let { answered += it.part }
        question = null
        settled = owned.keys
    }

    /** Goes on with a pick made before the phone was away. */
    fun restore(item: Item, had: Int) {
        byHand = Pick(item, had)
    }

    /** @return the question to show now */
    fun update(facts: Facts, now: Long): Plate.Question? {
        val recipes = (facts.owned.keys - owned.keys).filter { it.startsWith(RECIPE) }.mapNotNull { catalog.item(it.removePrefix(RECIPE)) }.filter { it.cost >= BIG_PRICE }
        owned = facts.owned
        since = owned.keys.associateWith { since[it] ?: now }
        settled = settled intersect owned.keys
        if (hero?.valve != facts.hero?.valve) first = null
        hero = facts.hero

        byRecipe = byRecipe.filter { RECIPE + it.valve in owned } + recipes
        byHand = byHand?.takeIf { count(it.item, owned) <= it.had && !facts.isEaten(it.item) }
        if (byPart != null && !isGoing(byPart, facts.candidates)) {
            byPart = null
            settled = emptySet()
        }
        first = first?.takeIf { it in facts.candidates } ?: facts.candidates.firstOrNull()
        if (byHand != null) return null
        turnToBoots(facts.candidates)
        if (!facts.isStarted) return Plate.Question(facts.candidates.take(OPTIONS), null).takeIf { byRecipe.isEmpty() && it.options.size > 1 }
        return weighParts(facts, now)
    }

    /** Plain boots are cheap, but nobody buys them for themselves. A goal that is begun goes first. */
    private fun turnToBoots(candidates: List<Item>) {
        val isBought = BOOTS in owned && !hasBoots
        hasBoots = BOOTS in owned
        if (isBought && goal?.let { catalog.pieces(it).any(owned::containsKey) } != true) byPart = candidates.firstOrNull(catalog::isBoots)
    }

    private fun weighParts(facts: Facts, now: Long): Plate.Question? {
        val inGoal = (byPart ?: first)?.let(catalog::pieces).orEmpty()
        val parts = owned.keys.filter { it !in settled && it !in inGoal && now - since.getValue(it) >= LIES }
            .mapNotNull(catalog::item)
            .filter { it.cost >= BIG_PRICE && it.valve !in hero?.recommended.orEmpty() }
            .sortedByDescending(Item::cost)
            .associateWith { part -> facts.candidates.filter { part.valve in catalog.pieces(it) } }

        question = question?.takeIf { asked -> parts.any { (part, options) -> part.valve == asked.part && options.size > 1 } }
        parts.forEach { (part, options) ->
            when {
                options.size == 1 -> return turnTo(options.first())
                options.isEmpty() || part.valve in answered -> settled += part.valve
                question == null && facts.isAtRest -> question = Asked(part.valve, now)
            }
        }
        val asked = question ?: return null
        val (part, options) = parts.entries.first { it.key.valve == asked.part }
        if (now - asked.since >= ANSWER) {
            answered += asked.part
            return turnTo(options.first())
        }
        return Plate.Question(options.take(OPTIONS), part).takeIf { facts.isAtRest }
    }

    private fun turnTo(item: Item): Plate.Question? {
        byPart = item
        question = null
        settled = owned.keys
        return null
    }

    /** These go into the hero at once and are never seen in a slot. */
    private fun Facts.isEaten(item: Item) = when (item.valve) {
        "aghanims_shard" -> hasShard
        "ultimate_scepter_2" -> hasScepter && "ultimate_scepter" !in owned
        else -> false
    }

    private fun isGoing(item: Item?, candidates: List<Item>) = item in candidates && catalog.pieces(item!!).any { it in owned }

    /** An item built further counts too: there is a dagger inside Swift Blink. */
    private fun count(item: Item, owned: Map<String, Int>): Int =
        owned.entries.sumOf { (name, amount) -> if (name == item.valve || catalog.item(name)?.let { item.valve in catalog.pieces(it) } == true) amount else 0 }

    private companion object {
        const val OPTIONS = 3
        const val LIES = 10_000L
        const val ANSWER = 20_000L
    }
}
