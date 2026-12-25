package n7.ad2.hero.page.internal.info.components

import androidx.compose.ui.graphics.Color
import n7.ad2.hero.page.resources.*
import n7.ad2.heroes.domain.model.AbilityBehavior
import n7.ad2.heroes.domain.model.AbilityKind
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.DamageType
import n7.ad2.heroes.domain.model.Dispellable
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.Role
import n7.ad2.heroes.domain.model.SpellImmunity
import n7.ad2.heroes.domain.model.TargetTeam
import org.jetbrains.compose.resources.StringResource

internal val HeroAttribute.label: StringResource
    get() = when (this) {
        HeroAttribute.STRENGTH -> Res.string.attr_strength
        HeroAttribute.AGILITY -> Res.string.attr_agility
        HeroAttribute.INTELLIGENCE -> Res.string.attr_intelligence
        HeroAttribute.UNIVERSAL -> Res.string.attr_universal
    }

internal val HeroAttribute.color: Color
    get() = when (this) {
        HeroAttribute.STRENGTH -> InfoColors.strength
        HeroAttribute.AGILITY -> InfoColors.agility
        HeroAttribute.INTELLIGENCE -> InfoColors.intelligence
        HeroAttribute.UNIVERSAL -> InfoColors.universal
    }

internal val AttackType.label: StringResource
    get() = when (this) {
        AttackType.MELEE -> Res.string.attack_melee
        AttackType.RANGED -> Res.string.attack_ranged
    }

internal val Role.label: StringResource
    get() = when (this) {
        Role.CARRY -> Res.string.role_carry
        Role.SUPPORT -> Res.string.role_support
        Role.NUKER -> Res.string.role_nuker
        Role.DISABLER -> Res.string.role_disabler
        Role.JUNGLER -> Res.string.role_jungler
        Role.DURABLE -> Res.string.role_durable
        Role.ESCAPE -> Res.string.role_escape
        Role.PUSHER -> Res.string.role_pusher
        Role.INITIATOR -> Res.string.role_initiator
    }

/** null where the place already says it: basic abilities, and the ones of Aghanim's upgrades wearing their badge. */
internal val AbilityKind.label: StringResource?
    get() = when (this) {
        AbilityKind.BASIC, AbilityKind.SCEPTER, AbilityKind.SHARD -> null
        AbilityKind.ULTIMATE -> Res.string.ability_kind_ultimate
        AbilityKind.INNATE -> Res.string.ability_kind_innate
        AbilityKind.EXTRA -> Res.string.ability_kind_extra
    }

internal val AbilityBehavior.label: StringResource
    get() = when (this) {
        AbilityBehavior.PASSIVE -> Res.string.behavior_passive
        AbilityBehavior.NO_TARGET -> Res.string.behavior_no_target
        AbilityBehavior.UNIT_TARGET -> Res.string.behavior_unit_target
        AbilityBehavior.POINT_TARGET -> Res.string.behavior_point_target
        AbilityBehavior.AOE -> Res.string.behavior_aoe
        AbilityBehavior.CHANNELLED -> Res.string.behavior_channelled
        AbilityBehavior.TOGGLE -> Res.string.behavior_toggle
        AbilityBehavior.DIRECTIONAL -> Res.string.behavior_directional
        AbilityBehavior.AUTOCAST -> Res.string.behavior_autocast
    }

internal val TargetTeam.label: StringResource
    get() = when (this) {
        TargetTeam.ALLIES -> Res.string.target_allies
        TargetTeam.ENEMIES -> Res.string.target_enemies
        TargetTeam.BOTH -> Res.string.target_both
    }

internal val DamageType.label: StringResource
    get() = when (this) {
        DamageType.PHYSICAL -> Res.string.damage_physical
        DamageType.MAGICAL -> Res.string.damage_magical
        DamageType.PURE -> Res.string.damage_pure
    }

internal val DamageType.color: Color
    get() = when (this) {
        DamageType.PHYSICAL -> InfoColors.physical
        DamageType.MAGICAL -> InfoColors.magical
        DamageType.PURE -> InfoColors.pure
    }

internal val SpellImmunity.label: StringResource
    get() = when (this) {
        SpellImmunity.YES -> Res.string.yes
        SpellImmunity.NO -> Res.string.no
        SpellImmunity.ALLIES_YES_ENEMIES_NO -> Res.string.immunity_allies_only
    }

internal val Dispellable.label: StringResource
    get() = when (this) {
        Dispellable.YES -> Res.string.yes
        Dispellable.STRONG -> Res.string.dispellable_strong
        Dispellable.NO -> Res.string.no
    }
