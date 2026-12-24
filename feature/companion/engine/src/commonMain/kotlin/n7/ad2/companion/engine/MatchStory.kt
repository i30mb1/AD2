package n7.ad2.companion.engine

import kotlinx.serialization.Serializable

/**
 * What the recording of a match says about it. No texts here, only facts.
 *
 * @property purchases finished items in the order they came
 * @property isRadiant the side of the player
 * @property isWhole the phone was there from the first minute and without long gaps
 * @property until seconds on the clock when the recording ends
 */
@Serializable
data class MatchStory(
    val purchases: List<StoryPurchase>,
    val deaths: List<StoryDeath>,
    val isRadiant: Boolean,
    val isTurbo: Boolean,
    val isWhole: Boolean,
    val until: Int,
)

/** @property at seconds on the clock, null - the item was there when the phone came back to the match */
@Serializable
data class StoryPurchase(val valve: String, val at: Int?)

/**
 * @property at seconds on the clock
 * @property seconds how long the hero was away
 * @property gold what the player had before the fight
 * @property causes what went wrong, the plainest is the first; empty when nothing can be said for sure
 */
@Serializable
data class StoryDeath(val at: Int, val place: MapShare?, val seconds: Int, val gold: Int, val causes: List<DeathCause>)

/** The order is the order of importance. The names are in the files on the phones of players: new ones only, no other names for the old. */
@Serializable
enum class DeathCause {
    /** Black King Bar was ready in the fight and was not used. */
    BAR_UNUSED,

    /** Three or more enemies were out of sight when the hero was over the river, and one of them came. */
    ENEMIES_MISSING,

    /** Over the river with nobody of the team around. */
    ALONE,

    /** Stayed on the map with almost no health. */
    LOW_HEALTH,

    /** The fight began with more gold than any part of an item costs. */
    GOLD_UNSPENT,

    /** One fight decided the match, and a purchase shortly before a long death took the gold of the buyback. */
    NO_BUYBACK,
}

/** One thing to do better in the next match. */
sealed interface Advice {

    /** The same mistake in [times] deaths out of [of]. */
    data class Deaths(val cause: DeathCause, val times: Int, val of: Int) : Advice

    /** The first big item came late; both times are minutes. */
    data class Sooner(val item: Item, val minute: Int, val usual: Int) : Advice
}

/** The whole match was seen, to its very end. */
fun MatchStory.isWholeIn(summary: MatchSummary): Boolean = isWhole && summary.isFinished && summary.durationSeconds - until < UNSEEN

/** null when nothing is sure: no advice is better than a made up one. */
fun MatchStory.advice(summary: MatchSummary, hero: Hero?, catalog: Catalog): Advice? {
    if (!isWholeIn(summary)) return null
    val counts = deaths.flatMap(StoryDeath::causes).groupingBy { it }.eachCount()
    // a lost match may have been lost by the one buyback that was not there
    counts[DeathCause.NO_BUYBACK]?.takeIf { summary.isWin == false }?.let { return Advice.Deaths(DeathCause.NO_BUYBACK, it, deaths.size) }
    val (cause, times) = counts.entries.sortedBy { it.key }.maxByOrNull { it.value }?.toPair() ?: return sooner(hero, catalog)
    return if (times >= HABIT) Advice.Deaths(cause, times, deaths.size) else sooner(hero, catalog)
}

private fun MatchStory.sooner(hero: Hero?, catalog: Catalog): Advice.Sooner? {
    if (isTurbo) return null
    val first = purchases.firstOrNull { purchase -> catalog.item(purchase.valve)?.let { it.cost >= BIG_ITEM && !catalog.isBoots(it) } == true } ?: return null
    val item = catalog.item(first.valve) ?: return null
    val minute = (first.at ?: return null) / 60
    val usual = hero?.builds?.minutes?.get(first.valve) ?: return null
    return if (minute - usual >= LATE) Advice.Sooner(item, minute, usual) else null
}

private const val HABIT = 2

/** Seconds of the match without the phone that change nothing. */
private const val UNSEEN = 120
private const val BIG_ITEM = 2000

/** Minutes. */
private const val LATE = 4
