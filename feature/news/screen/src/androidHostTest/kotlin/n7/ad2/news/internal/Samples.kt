package n7.ad2.news.internal

import n7.ad2.items.domain.model.News
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchEntry
import n7.ad2.items.domain.model.PatchMark
import n7.ad2.items.domain.model.PatchNote
import n7.ad2.items.domain.model.PatchPart
import n7.ad2.items.domain.model.PatchSection
import n7.ad2.items.domain.model.PatchSectionKind
import n7.ad2.items.domain.model.PatchTarget

internal fun post(number: Int, isOfficial: Boolean = false) =
    News("Post $number", urlImage = "", loadedFromPage = 1, articleUrl = "https://steam/$number", date = 0, source = "PCGamesN", author = "", isOfficial = isOfficial)

private fun notes(vararg lines: String) = listOf(PatchPart(lines.map { PatchNote(it) }))

/** Axe, a new item under a heading, a change of the whole game. */
internal val patch = Patch(
    version = "7.42a",
    date = 1_795_507_200,
    sections = listOf(
        PatchSection(
            PatchSectionKind.HEROES,
            listOf(
                PatchEntry("Abaddon", target = PatchTarget.Hero("Abaddon"), parts = notes("Armor decreased by 1")),
                PatchEntry(
                    title = "Axe",
                    target = PatchTarget.Hero("Axe"),
                    parts = notes("Strength increased") +
                        PatchPart(listOf(PatchNote("Radius decreased"), PatchNote("With the talent too", indent = 1, info = "One\nTwo")), title = "Berserker's Call") +
                        PatchPart(listOf(PatchNote("Level 10 talent is gone")), isTalents = true),
                ),
            ),
        ),
        PatchSection(
            PatchSectionKind.ITEMS,
            listOf(
                PatchEntry("Upgrades", isHeading = true),
                PatchEntry("Nemesis Curse", mark = PatchMark("New item", isNew = true), parts = notes("Costs 900 gold")),
                PatchEntry("Eye of Skadi", target = PatchTarget.Item("eye_of_skadi"), parts = notes("All attributes decreased")),
            ),
        ),
        PatchSection(PatchSectionKind.GENERAL, listOf(PatchEntry("Global mechanics", isHeading = true, parts = listOf(PatchPart(listOf(PatchNote("Gold", isTitle = true), PatchNote("Less gold"))))))),
    ),
)
