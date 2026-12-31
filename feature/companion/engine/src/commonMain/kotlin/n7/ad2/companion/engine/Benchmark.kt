package n7.ad2.companion.engine

import kotlin.math.abs
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the player did for the team. Dota does not send it, and a support has much less gold than a core on the same hero. */
@Serializable
enum class Role {
    @SerialName("core")
    CORE,

    @SerialName("support")
    SUPPORT,
}

/**
 * What nine players of a hero have, from the poorest to the richest: one of ten has less than the first, nine of ten less than the last.
 *
 * @property gold per minute, rounded down to a step of 10
 * @property lastHits per ten minutes, rounded down to a step of 2
 */
@Serializable
data class Benchmark(val gold: List<Int>, val lastHits: List<Int>)

/** How many players of ten on the same hero had less, 1..9; null - it is nothing to tell about. */
data class Comparison(val gold: Int?, val lastHits: Int?)

/** Made by build_benchmarks.py of feature/companion/tools. */
private val known: Map<String, Map<Role, Benchmark>> by lazy { Json.decodeFromString(readResource("benchmarks")) }

/** null when there is nothing to compare with: Turbo has other numbers, and of half a match nobody knows whether it was Turbo. */
fun benchmarks(summary: MatchSummary, story: MatchStory?): Map<Role, Benchmark>? =
    if (story?.isWholeIn(summary) == true && !story.isTurbo) known[summary.heroValve] else null

/** The role with the nearer middle player. */
fun Map<Role, Benchmark>.guess(summary: MatchSummary): Role = minBy { (_, usual) ->
    farFrom(usual.gold, summary.goldPerMinute.toFloat()) + farFrom(usual.lastHits, summary.lastHitsInTen)
}.key

private fun farFrom(usual: List<Int>, value: Float): Float = usual[usual.size / 2].let { abs(value - it) / it }

fun Benchmark.compare(summary: MatchSummary) = Comparison(poorer(gold, GOLD_STEP, summary.goldPerMinute.toFloat()), poorer(lastHits, LAST_HITS_STEP, summary.lastHitsInTen))

/** The numbers are rounded down, so who is in the same [step] may have more. */
private fun poorer(usual: List<Int>, step: Int, value: Float): Int? = usual.count { value >= it + step }.takeIf { it > 0 }

private val MatchSummary.lastHitsInTen: Float get() = if (durationSeconds > 0) lastHits * 600f / durationSeconds else 0f

private const val GOLD_STEP = 10
private const val LAST_HITS_STEP = 2
