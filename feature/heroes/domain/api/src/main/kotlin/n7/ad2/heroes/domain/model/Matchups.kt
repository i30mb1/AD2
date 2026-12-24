package n7.ad2.heroes.domain.model

import java.time.LocalDate

/**
 * Whom a hero is strong and weak against in ordinary matches, the clearest enemy first.
 *
 * @property day when the numbers were collected
 * @property winrate how often the hero wins at all, percent
 */
class Matchups(val day: LocalDate, val winrate: Double, val strong: List<Matchup>, val weak: List<Matchup>)

/**
 * @property advantage by how many percent more often the hero wins against [heroName] than the strength of the two alone suggests, below zero is less often
 * @property winrate how often the hero wins against [heroName], percent
 */
data class Matchup(val heroName: String, val avatarUrl: String, val advantage: Double, val winrate: Double)
