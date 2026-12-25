package n7.ad2.sections.internal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import n7.ad2.games.room.GameMode

/** In the order of the bar. */
internal enum class Section { HEROES, ITEMS, MATCH, NEWS, GAMES }

/** The news, the matches and the streams share one section: a bar of the iPhone has no room for more than five. */
internal enum class NewsPart { NEWS, TOURNAMENTS, STREAMS }

internal sealed interface Page {
    data class Root(val section: Section) : Page
    data class Hero(val name: String) : Page
    data class Item(val key: String) : Page
    data class Article(val id: String) : Page
    data class Match(val url: String) : Page
    data class Stream(val login: String) : Page

    /** @param number makes the same game that is played again a new page */
    data class Game(val id: String, val mode: GameMode, val isDaily: Boolean, val number: Int) : Page
}

/** Where the player is: the picked section and what is opened over each of them. */
internal class Route(start: Section, private val onSection: (Section) -> Unit) {

    var section by mutableStateOf(start)
        private set

    var newsPart by mutableStateOf(NewsPart.NEWS)

    private val pages = Section.entries.associateWith { mutableStateListOf<Page>(Page.Root(it)) }
    private var games = 0

    fun pages(section: Section): List<Page> = pages.getValue(section)

    /** The one that is open already leads to its beginning, as everywhere on the iPhone. */
    fun pick(section: Section) {
        if (section == this.section) return pages.getValue(section).run { removeRange(1, size) }
        // the room with the others is left with the section, see SectionsApp: their game is over for this player
        pages.getValue(Section.GAMES).removeAll { it is Page.Game && it.mode != GameMode.SOLO }
        this.section = section
        onSection(section)
    }

    fun open(page: Page) {
        val pages = pages.getValue(section)
        val opened = pages.indexOf(page)
        if (opened < 0) pages.add(page) else pages.removeRange(opened + 1, pages.size)
    }

    fun openGame(id: String, mode: GameMode, isDaily: Boolean = false) = open(Page.Game(id, mode, isDaily, ++games))

    fun back() {
        val pages = pages.getValue(section)
        if (pages.size > 1) pages.removeAt(pages.lastIndex)
    }
}
