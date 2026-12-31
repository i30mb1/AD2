package n7.ad2.news.domain.internal

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.items.domain.model.PatchVersion

// What the patch pages of dota2.com are built from. Nobody has promised its fields, so each of them may be missing.

@Serializable
internal data class ValvePatchList(val patches: List<ValvePatchVersion> = emptyList())

/** [date] is unix seconds. */
@Serializable
internal data class ValvePatchVersion(@SerialName("patch_number") val version: String = "", @SerialName("patch_timestamp") val date: Long = 0)

@Serializable
internal data class ValvePatch(
    @SerialName("patch_number") val version: String = "",
    @SerialName("patch_timestamp") val date: Long = 0,
    @SerialName("general_notes") val general: List<ValveGeneral> = emptyList(),
    val items: List<ValveItem> = emptyList(),
    @SerialName("neutral_items") val neutralItems: List<ValveItem> = emptyList(),
    val heroes: List<ValveHero> = emptyList(),
    @SerialName("neutral_creeps") val creeps: List<ValveCreep> = emptyList(),
)

@Serializable
internal data class ValveGeneral(val title: String = "", @SerialName("generic") val notes: List<ValveNote> = emptyList())

/** [title] is what a new item is called new with, or the text of a heading, which has no [id]. */
@Serializable
internal data class ValveItem(
    @SerialName("ability_id") val id: Long = HEADING,
    val title: String = "",
    @SerialName("ability_notes") val notes: List<ValveNote> = emptyList(),
) {
    val isHeading get() = id == HEADING

    private companion object {
        const val HEADING = -1L
    }
}

@Serializable
internal data class ValveHero(
    @SerialName("hero_id") val id: Long = 0,
    @SerialName("hero_notes") val notes: List<ValveNote> = emptyList(),
    val abilities: List<ValveAbility> = emptyList(),
    val subsections: List<ValveFacet> = emptyList(),
    @SerialName("talent_notes") val talents: List<ValveNote> = emptyList(),
)

@Serializable
internal data class ValveAbility(@SerialName("ability_id") val id: Long = 0, @SerialName("ability_notes") val notes: List<ValveNote> = emptyList())

/** The heroes had them until 7.41. */
@Serializable
internal data class ValveFacet(
    val title: String = "",
    @SerialName("general_notes") val notes: List<ValveNote> = emptyList(),
    val abilities: List<ValveAbility> = emptyList(),
    @SerialName("talent_notes") val talents: List<ValveNote> = emptyList(),
)

@Serializable
internal data class ValveCreep(
    @SerialName("localized_name") val name: String = "",
    @SerialName("is_general_note") val isHeading: Boolean = false,
    @SerialName("neutral_creep_notes") val notes: List<ValveNote> = emptyList(),
)

/** Both texts are html, [indent] begins with 1. */
@Serializable
internal data class ValveNote(@SerialName("note") val text: String = "", @SerialName("indent_level") val indent: Int = 1, val info: String = "")

private val json = Json {
    ignoreUnknownKeys = true
    // a number instead of a text or a null must not lose the whole patch
    isLenient = true
    coerceInputValues = true
}

/** It becomes a part of an address and of the name of a file. */
private val VERSION = Regex("""\d+\.\d+[a-z]?""")

/** The newest first. */
internal fun parsePatchVersions(answer: String): List<PatchVersion> = json.decodeFromString<ValvePatchList>(answer).patches
    .filter { VERSION.matches(it.version) }
    .sortedByDescending { it.date }
    .map { PatchVersion(it.version, it.date) }
    .also { require(it.isNotEmpty()) { "no patches in the answer" } }

internal fun parseValvePatch(answer: String): ValvePatch = json.decodeFromString<ValvePatch>(answer).also { require(it.version.isNotEmpty()) { "no patch in the answer" } }
