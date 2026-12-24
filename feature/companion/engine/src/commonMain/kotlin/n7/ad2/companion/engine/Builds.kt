package n7.ad2.companion.engine

import kotlin.math.pow

/**
 * What the professionals built on a hero: Valve names of finished items in the order of their purchase.
 *
 * @property now builds of the last weeks
 * @property before older ones, for the heroes that are rarely picked
 * @property minutes when an item is usually there, only for the items that were bought often enough
 */
data class Builds(val now: List<List<String>>, val before: List<List<String>> = emptyList(), val minutes: Map<String, Int> = emptyMap()) {

    /** All the builds together. */
    val items: Set<String> by lazy { (now + before).flatten().toSet() }
}

/**
 * Says what is bought next: every build votes for what it has further, and the more it looks like the purchases of the player,
 * the more its vote is worth. So a hero of two roles gets the items of the right one without anybody naming the role.
 * The numbers were chosen on matches the builds do not have: the next purchase is the first here in 42 cases of 100
 * and among the first three in 68.
 */
internal class BuildVotes(private val catalog: Catalog) {

    /**
     * @param bought finished items the player had
     * @param enemies Valve names of heroes: what is bought against them goes up
     * @param isWanted the item makes sense now
     * @return the best is the first
     */
    fun order(builds: Builds, bought: Set<String>, enemies: Set<String>, isWanted: (String) -> Boolean): List<String> {
        val votes = mutableMapOf<String, Double>()
        fun vote(build: List<String>, worth: Double) {
            var weight = worth * likeness(build, bought)
            // a small item says nothing about the late upgrade of it
            val done = build.indexOfLast { item -> bought.any { it == item || item in pieces(it) } }
            build.forEachIndexed { place, item ->
                when {
                    !isWanted(item) -> Unit
                    place < done -> votes[item] = (votes[item] ?: 0.0) + weight * PASSED_OVER
                    else -> {
                        votes[item] = (votes[item] ?: 0.0) + weight
                        weight *= LATER
                    }
                }
            }
        }
        builds.now.forEach { vote(it, worth = 1.0) }
        builds.before.forEach { vote(it, worth = OLD) }
        return votes.mapValues { (item, weight) -> enemies.fold(weight) { sum, enemy -> sum * (catalog.against[item]?.get(enemy) ?: 1f) } }
            .entries.sortedByDescending { it.value }.map { it.key }
    }

    /** 1 - everything that was bought is in the build too, as itself or inside of something. */
    private fun likeness(build: List<String>, bought: Set<String>): Double {
        val same = bought.count { item -> item in build || build.any { item in pieces(it) } }
        val share = (1.0 + same) / (1 + bought.size)
        return share.pow(STRICT)
    }

    private val known = mutableMapOf<String, Set<String>>()

    private fun pieces(valve: String) = known.getOrPut(valve) { catalog.item(valve)?.let(catalog::pieces).orEmpty() }

    private companion object {
        const val OLD = .15

        /** The item after the next one gets so much of the vote. */
        const val LATER = .6
        const val STRICT = 8

        /** The player has later things of the build and goes without this one. */
        const val PASSED_OVER = .25
    }
}
