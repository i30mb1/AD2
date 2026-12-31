package n7.ad2.news.domain.internal

import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchEntry
import n7.ad2.items.domain.model.PatchMark
import n7.ad2.items.domain.model.PatchNote
import n7.ad2.items.domain.model.PatchPart
import n7.ad2.items.domain.model.PatchSection
import n7.ad2.items.domain.model.PatchSectionKind

/** Makes a patch of the answer of Valve, fails while nothing is written there. What the app can not name is left out: a number says nothing to a player. */
internal class PatchReader(private val names: PatchNames, private val language: String) {

    fun read(answer: String): Patch {
        val patch = parseValvePatch(answer)
        val sections = PatchSectionKind.entries.map { kind ->
            val entries = when (kind) {
                PatchSectionKind.HEROES -> patch.heroes.mapNotNull(::hero).sortedBy { it.title }
                PatchSectionKind.ITEMS -> patch.items.mapNotNull(::item)
                PatchSectionKind.NEUTRAL_ITEMS -> patch.neutralItems.mapNotNull(::item)
                PatchSectionKind.GENERAL -> patch.general.map { PatchEntry(patchText(it.title).orEmpty(), isHeading = true, parts = parts(it.notes)) }
                PatchSectionKind.CREEPS -> patch.creeps.map { PatchEntry(patchText(it.name).orEmpty(), isHeading = it.isHeading, parts = parts(it.notes)) }
            }
            PatchSection(kind, entries.filter { isTold(kind, it) })
        }.filter { it.entries.isNotEmpty() }
        check(sections.isNotEmpty()) { "nothing is written about ${patch.version} yet" }
        return Patch(patch.version, patch.date, sections)
    }

    /** The changes of the whole game are clear without a title, the ones of a nameless creep are not. */
    private fun isTold(kind: PatchSectionKind, entry: PatchEntry): Boolean = when {
        entry.title.isEmpty() -> kind == PatchSectionKind.GENERAL && entry.parts.isNotEmpty()
        else -> entry.isHeading || entry.mark != null || entry.parts.isNotEmpty()
    }

    private fun hero(hero: ValveHero): PatchEntry? = names.hero(hero.id, language)?.let { known ->
        val parts = parts(hero.notes) + hero.abilities.mapNotNull(::ability) + hero.subsections.flatMap(::facet) + talents(hero.talents)
        PatchEntry(known.name, known.image, known.target, parts = parts)
    }

    private fun item(item: ValveItem): PatchEntry? {
        val title = patchText(item.title)
        if (item.isHeading) return title?.let { PatchEntry(it, isHeading = true, parts = parts(item.notes)) }
        // an item newer than the app is at least a "New item"
        val known = names.item(item.id, language) ?: return title?.let { PatchEntry(it, parts = parts(item.notes)) }
        val mark = title?.let { PatchMark(it, isNew = NEW in item.title) }
        return PatchEntry(known.name, known.image, known.target, mark, parts = parts(item.notes))
    }

    private fun ability(ability: ValveAbility): PatchPart? {
        val known = names.ability(ability.id, language) ?: return null
        return parts(ability.notes).firstOrNull()?.copy(title = known.name, image = known.image)
    }

    /** Its name stands over the abilities it changes. */
    private fun facet(facet: ValveFacet): List<PatchPart> {
        val inside = facet.abilities.mapNotNull(::ability) + talents(facet.talents)
        val notes = notes(facet.notes)
        val title = patchText(facet.title)?.takeIf { it != NO_TITLE }
        return if (notes.isEmpty() && (inside.isEmpty() || title == null)) inside else listOf(PatchPart(notes, title)) + inside
    }

    private fun talents(notes: List<ValveNote>): List<PatchPart> = parts(notes).map { it.copy(isTalents = true) }

    private fun parts(notes: List<ValveNote>): List<PatchPart> = listOfNotNull(notes(notes).takeIf { it.isNotEmpty() }?.let { PatchPart(it) })

    private fun notes(notes: List<ValveNote>): List<PatchNote> {
        // the lines of a new item are all one step deeper
        val first = notes.minOfOrNull { it.indent } ?: 0
        // the lines under the one that is not told would tell about a wrong thing
        var untold = Int.MAX_VALUE
        return notes.filter { note ->
            if (note.indent <= untold) untold = if (UNFILLED.containsMatchIn(note.text)) note.indent else Int.MAX_VALUE
            untold == Int.MAX_VALUE
        }.mapNotNull { note -> patchText(note.text)?.let { PatchNote(it, note.indent - first, isTitle = TITLE in note.text, info = patchText(note.info)) } }
    }

    private companion object {
        const val NEW = """class="New""""
        const val TITLE = """class="Subtitle""""

        /** So Valve calls a facet it forgot to name. */
        const val NO_TITLE = "NO FACET TITLE"
    }
}

private val LINE_BREAK = Regex("""<\s*br\s*/?\s*>""", RegexOption.IGNORE_CASE)
private val TAG = Regex("""</?[a-zA-Z][^>]*>""")
private val SPACES = Regex("""[ \t]+""")
private val EMPTY_LINES = Regex("""\s*\n\s*""")

/** `%radius%`, `{s:value}` and `#DOTA_Patch_Title`: Valve forgot to put a number or a word there. */
private val UNFILLED = Regex("""%[A-Za-z_]\w*%|\{[^\}]*\}|#DOTA_\w+""")
private val ENTITIES = mapOf("&nbsp;" to " ", "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"", "&#39;" to "'", "&amp;" to "&")

/** The text of a piece of html, null when nothing is left of it or a part of it is missing: a sentence without its number is not true any more. */
internal fun patchText(html: String): String? {
    val plain = html.replace(LINE_BREAK, "\n").replace(TAG, "")
    if (UNFILLED.containsMatchIn(plain)) return null
    val text = ENTITIES.entries.fold(plain) { text, (entity, sign) -> text.replace(entity, sign) }
    return text.replace("%%", "%").replace(SPACES, " ").replace(EMPTY_LINES, "\n").trim().ifEmpty { null }
}
