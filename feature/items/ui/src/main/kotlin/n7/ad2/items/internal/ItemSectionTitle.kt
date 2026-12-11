package n7.ad2.items.internal

import n7.ad2.feature.items.ui.R

/** The name of a shop section in the language of the app; null for a section the app does not know, it keeps the name from the data. */
internal fun sectionTitleRes(type: String): Int? = when (type.trim().lowercase()) {
    "consumables" -> R.string.items_section_consumables
    "attributes" -> R.string.items_section_attributes
    "equipment" -> R.string.items_section_equipment
    "miscellaneous" -> R.string.items_section_miscellaneous
    "secret" -> R.string.items_section_secret
    "accessories" -> R.string.items_section_accessories
    "support" -> R.string.items_section_support
    "magical" -> R.string.items_section_magical
    "armor" -> R.string.items_section_armor
    "weapons" -> R.string.items_section_weapons
    "artifacts" -> R.string.items_section_artifacts
    "boss rewards" -> R.string.items_section_boss_rewards
    "neutral items tier 1" -> R.string.items_section_neutral_1
    "neutral items tier 2" -> R.string.items_section_neutral_2
    "neutral items tier 3" -> R.string.items_section_neutral_3
    "neutral items tier 4" -> R.string.items_section_neutral_4
    "neutral items tier 5" -> R.string.items_section_neutral_5
    else -> null
}
