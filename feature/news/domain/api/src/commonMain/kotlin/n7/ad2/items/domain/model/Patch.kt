package n7.ad2.items.domain.model

/** A patch in the list of Valve, "7.42a". [date] is unix seconds. */
data class PatchVersion(val version: String, val date: Long)

/** What Valve has changed in the game, in the language of the app. A section without changes is not in [sections]. */
data class Patch(val version: String, val date: Long, val sections: List<PatchSection>) {

    /** Whether something about [target] is written in it. */
    fun touches(target: PatchTarget): Boolean = sections.any { section -> section.entries.any { it.target == target } }
}

data class PatchSection(val kind: PatchSectionKind, val entries: List<PatchEntry>)

/** In the order they are read. */
enum class PatchSectionKind { HEROES, ITEMS, NEUTRAL_ITEMS, GENERAL, CREEPS }

/**
 * A hero, an item or a creep, or a heading: what is after it belongs to it until the next one.
 *
 * @param title empty when Valve has not named a part of the general changes
 * @param image a file of the app, null when the thing is newer than the app
 * @param target what has a page of its own in the app
 * @param mark "New item", in the words of Valve
 */
data class PatchEntry(
    val title: String,
    val image: String? = null,
    val target: PatchTarget? = null,
    val mark: PatchMark? = null,
    val isHeading: Boolean = false,
    val parts: List<PatchPart> = emptyList(),
)

/** Not a new thing is a reworked one. */
data class PatchMark(val text: String, val isNew: Boolean)

sealed interface PatchTarget {
    data class Hero(val name: String) : PatchTarget

    /** @param key the folder of the item in the assets */
    data class Item(val key: String) : PatchTarget
}

/** @param title of an ability, null for the changes of the thing itself and for the talents */
data class PatchPart(val notes: List<PatchNote>, val title: String? = null, val image: String? = null, val isTalents: Boolean = false)

/**
 * A line of the changes. [indent] is 0 for the main ones, the deeper tell more about the line over them.
 *
 * @param isTitle it names the lines under it and is not a change
 * @param info why it is so or what comes out of it
 */
data class PatchNote(val text: String, val indent: Int = 0, val isTitle: Boolean = false, val info: String? = null)
