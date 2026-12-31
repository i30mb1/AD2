package n7.ad2.heroes.domain.model

/**
 * Whom to take against the enemies of a match, the best is the first.
 *
 * @property day when the numbers were collected, e.g. 2026-12-31
 */
class Counterpicks(val day: String, val heroes: List<Counterpick>)

/**
 * @property roles what the hero is taken for in the first place
 * @property strong the enemies he is strong against, the clearest is the first: his page or the page of the enemy says the same
 */
data class Counterpick(val heroName: String, val avatarUrl: String, val roles: Set<Role>, val strong: List<String>, val weak: List<String>)
