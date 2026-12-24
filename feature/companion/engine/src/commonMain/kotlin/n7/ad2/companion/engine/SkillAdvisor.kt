package n7.ad2.companion.engine

/**
 * The order in which the professionals level a hero.
 *
 * @property steps Valve names of abilities and talents as "10left", only "10" when nobody knows the side
 * @property names how the abilities are called in the game
 * @property keys the usual buttons of the abilities: Q, W, E, D, F, R
 * @property ultimateLevels when the hero can put a point into [ultimate]
 * @property extraPoints levels that give one more point, only Invoker has them
 */
data class SkillBuild(
    val steps: List<String>,
    val names: Map<String, String>,
    val ultimate: String?,
    val keys: Map<String, Char> = emptyMap(),
    val ultimateLevels: List<Int> = listOf(6, 12, 18),
    val extraPoints: List<Int> = emptyList(),
)

/** Where to put the point that is free now. */
sealed interface Skill {
    /** @property key the usual button, null when nobody knows it */
    data class Ability(val valve: String, val name: String, val key: Char? = null) : Skill

    /**
     * @property level 10, 15, 20 or 25
     * @property side null when nobody knows which one is better, or only one is left
     * @property taken levels that have a talent already
     */
    data class Talent(val level: Int, val side: Side?, val taken: Set<Int> = emptySet()) : Skill

    enum class Side { LEFT, RIGHT }
}

/** A talent has points of its own, so it and an ability can be free together: the talent goes first. */
internal fun nextSkill(build: SkillBuild, hero: GsiHero, abilities: Map<String, Int>, talents: Set<Int>): Skill? =
    // in Ability Draft the hero has the abilities of others
    if (abilities.isNotEmpty() && build.names.keys.none { it in abilities }) null else nextTalent(build, hero.level, talents) ?: nextAbility(build, hero, abilities)

/** @param talents the numbers of the taken ones: 1 and 2 are the sides of the level 10, 7 and 8 of the level 25 */
private fun nextTalent(build: SkillBuild, level: Int, talents: Set<Int>): Skill.Talent? {
    if (talents.size >= TALENT_POINTS.count { it <= level }) return null
    val taken = talents.map { 10 + (it - 1) / 2 * 5 }
    val next = build.steps.firstOrNull { it !in build.names && it.tier <= level && it.tier !in taken }
    // from the level 27 on it is the other talent of a pair
    val tier = next?.tier ?: taken.sorted().firstOrNull { one -> taken.count { it == one } == 1 } ?: return null
    return Skill.Talent(tier, next?.side, taken.toSet())
}

private fun nextAbility(build: SkillBuild, hero: GsiHero, abilities: Map<String, Int>): Skill.Ability? {
    val own = build.names.keys
    // Kez has two sets of buttons and only one is sent: the levels of the other are unknown
    if (!abilities.keys.containsAll(own)) return null
    if (hero.level + build.extraPoints.count { it <= hero.level } - own.sumOf(abilities::getValue) - hero.attributes <= 0) return null

    val points = mutableMapOf<String, Int>()
    val open = build.steps.filter { step ->
        val point = (points[step] ?: 0) + 1
        points[step] = point
        step in own && point > abilities.getValue(step) &&
            hero.level >= if (step == build.ultimate) build.ultimateLevels.getOrElse(point - 1) { Int.MAX_VALUE } else point * 2 - 1
    }
    val next = open.firstOrNull { it == build.ultimate } ?: open.firstOrNull() ?: return null
    return Skill.Ability(next, build.names.getValue(next), build.keys[next])
}

/** The last four are for the talents that were not chosen. */
private val TALENT_POINTS = listOf(10, 15, 20, 25, 27, 28, 29, 30)

private val String.tier get() = take(2).toInt()
private val String.side
    get() = when (drop(2)) {
        "left" -> Skill.Side.LEFT
        "right" -> Skill.Side.RIGHT
        else -> null
    }
