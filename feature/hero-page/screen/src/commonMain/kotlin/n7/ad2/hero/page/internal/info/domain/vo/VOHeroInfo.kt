package n7.ad2.hero.page.internal.info.domain.vo

import n7.ad2.heroes.domain.model.Ability
import n7.ad2.heroes.domain.model.AbilityKind
import n7.ad2.heroes.domain.model.HeroDescription

/**
 * Everything the "Info" tab shows, blocks without data are simply not drawn.
 * Abilities are split into groups in the order the game shows them.
 */
data class VOHeroInfo(
    val description: HeroDescription,
    val abilityGroups: List<VOAbilityGroup>,
)

data class VOAbilityGroup(val group: Group, val abilities: List<Ability>) {
    enum class Group { INNATE, MAIN, EXTRA }
}

internal fun HeroDescription.toVOHeroInfo(): VOHeroInfo {
    // abilities Aghanim's Scepter or Shard give are shown with the other upgrades of these items
    val groups = abilities.groupBy { ability ->
        when (ability.kind) {
            AbilityKind.INNATE -> VOAbilityGroup.Group.INNATE
            AbilityKind.BASIC, AbilityKind.ULTIMATE -> VOAbilityGroup.Group.MAIN
            AbilityKind.EXTRA -> VOAbilityGroup.Group.EXTRA
            AbilityKind.SCEPTER, AbilityKind.SHARD -> null
        }
    }
    return VOHeroInfo(this, VOAbilityGroup.Group.entries.mapNotNull { group -> groups[group]?.let { VOAbilityGroup(group, it) } })
}
