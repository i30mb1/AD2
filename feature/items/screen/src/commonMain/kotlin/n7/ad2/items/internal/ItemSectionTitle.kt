package n7.ad2.items.internal

import n7.ad2.items.resources.*
import org.jetbrains.compose.resources.StringResource

/** The name of a shop section in the language of the app; null for a section the app does not know, it keeps the name from the data. */
internal fun sectionTitleRes(type: String): StringResource? = when (type.trim().lowercase()) {
    "consumables" -> Res.string.items_section_consumables
    "attributes" -> Res.string.items_section_attributes
    "equipment" -> Res.string.items_section_equipment
    "miscellaneous" -> Res.string.items_section_miscellaneous
    "secret" -> Res.string.items_section_secret
    "accessories" -> Res.string.items_section_accessories
    "support" -> Res.string.items_section_support
    "magical" -> Res.string.items_section_magical
    "armor" -> Res.string.items_section_armor
    "weapons" -> Res.string.items_section_weapons
    "artifacts" -> Res.string.items_section_artifacts
    "boss rewards" -> Res.string.items_section_boss_rewards
    "neutral items tier 1" -> Res.string.items_section_neutral_1
    "neutral items tier 2" -> Res.string.items_section_neutral_2
    "neutral items tier 3" -> Res.string.items_section_neutral_3
    "neutral items tier 4" -> Res.string.items_section_neutral_4
    "neutral items tier 5" -> Res.string.items_section_neutral_5
    else -> null
}
