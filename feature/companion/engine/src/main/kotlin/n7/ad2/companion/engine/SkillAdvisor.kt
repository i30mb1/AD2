package n7.ad2.companion.engine

/**
 * The order in which the professionals level a hero.
 *
 * @property steps Valve names of abilities and talents as "10left", only "10" when nobody knows the side
 * @property names how the abilities are called in the game
 */
data class SkillBuild(val steps: List<String>, val names: Map<String, String>, val ultimate: String?)

/** Where to put the point that is free now. */
sealed interface Skill {
    data class Ability(val valve: String, val name: String) : Skill

    /** @property side null when nobody knows which one is better */
    data class Talent(val level: Int, val side: Side?) : Skill

    enum class Side { LEFT, RIGHT }
}

/** @param talents levels of the talents that are taken: 10, 15, 20, 25 */
internal fun nextSkill(build: SkillBuild, hero: GsiHero, abilities: Map<String, Int>, talents: Set<Int>): Skill? {
    val own = build.names.keys
    // Kez has two sets of buttons and only one is sent: the levels of the other are unknown
    if (!abilities.keys.containsAll(own)) return null
    val free = hero.level - own.sumOf(abilities::getValue) - talents.size - hero.attributes
    if (free <= 0) return null

    val points = mutableMapOf<String, Int>()
    val open = build.steps.filterIndexed { index, step ->
        val point = points.merge(step, 1, Int::plus)!!
        when {
            step !in own -> step.tier !in talents && hero.level >= step.tier
            point <= abilities.getValue(step) -> false
            step == build.ultimate -> hero.level > index
            else -> hero.level >= point * 2 - 1
        }
    }
    val next = open.firstOrNull { it == build.ultimate } ?: open.firstOrNull() ?: return null
    return build.names[next]?.let { Skill.Ability(next, it) } ?: Skill.Talent(next.tier, next.side)
}

private val String.tier get() = take(2).toInt()
private val String.side
    get() = when (drop(2)) {
        "left" -> Skill.Side.LEFT
        "right" -> Skill.Side.RIGHT
        else -> null
    }
