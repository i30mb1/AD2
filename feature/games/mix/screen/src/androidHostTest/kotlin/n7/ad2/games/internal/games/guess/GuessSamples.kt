package n7.ad2.games.internal.games.guess

import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.Role

internal val axe = GuessHero("Axe", "", HeroAttribute.STRENGTH, AttackType.MELEE, complexity = 1, roles = setOf(Role.CARRY, Role.DISABLER, Role.DURABLE, Role.INITIATOR), attackRange = 150)
internal val invoker =
    GuessHero("Invoker", "", HeroAttribute.INTELLIGENCE, AttackType.RANGED, complexity = 3, roles = setOf(Role.CARRY, Role.NUKER, Role.DISABLER, Role.ESCAPE, Role.PUSHER), attackRange = 600)
