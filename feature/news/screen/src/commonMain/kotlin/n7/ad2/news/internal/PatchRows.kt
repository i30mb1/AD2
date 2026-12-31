package n7.ad2.news.internal

import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchEntry
import n7.ad2.items.domain.model.PatchNote
import n7.ad2.items.domain.model.PatchPart
import n7.ad2.items.domain.model.PatchSection
import n7.ad2.items.domain.model.PatchSectionKind

/** A patch as the lines of a list: a large one has two thousand of them, only the ones on the screen are built. [key] is the patch and the place in it. */
internal sealed interface PatchRow {
    val key: String

    /** @param count null when it is not a list of things */
    data class Section(override val key: String, val kind: PatchSectionKind, val count: Int?) : PatchRow
    data class Entry(override val key: String, val entry: PatchEntry) : PatchRow
    data class Part(override val key: String, val part: PatchPart) : PatchRow
    data class Note(override val key: String, val note: PatchNote) : PatchRow
}

/** @param kind the section to leave, null is all of them */
internal fun Patch.rows(kind: PatchSectionKind?): List<PatchRow> = buildList {
    sections.filter { kind == null || it.kind == kind }.forEach { section ->
        // what is open in one patch must not be open in the same place of another
        val sectionKey = "$version/${section.kind.name}"
        add(PatchRow.Section(sectionKey, section.kind, section.count))
        section.entries.forEachIndexed { entryIndex, entry ->
            val entryKey = "$sectionKey/$entryIndex"
            if (entry.title.isNotEmpty()) add(PatchRow.Entry(entryKey, entry))
            entry.parts.forEachIndexed { partIndex, part ->
                val partKey = "$entryKey/$partIndex"
                if (part.title != null || part.isTalents) add(PatchRow.Part(partKey, part))
                part.notes.forEachIndexed { index, note -> add(PatchRow.Note("$partKey/$index", note)) }
            }
        }
    }
}

/** Null when it has only headings. */
internal val PatchSection.count: Int? get() = entries.count { !it.isHeading }.takeIf { it > 0 }
