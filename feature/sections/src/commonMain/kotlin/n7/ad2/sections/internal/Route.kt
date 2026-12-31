package n7.ad2.sections.internal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import n7.ad2.drawer.menu.VOMenuType
import n7.ad2.games.room.GameMode
import n7.ad2.items.domain.model.PatchTarget

/** Has view models and something typed or scrolled of its own. */
internal sealed interface Place

/** In the order of the menu. "My match" is not one of them: it opens over the menu. */
internal enum class Section(val card: VOMenuType) : Place {
    HEROES(VOMenuType.HEROES),
    ITEMS(VOMenuType.ITEMS),
    NEWS(VOMenuType.NEWS),
    TOURNAMENTS(VOMenuType.TOURNAMENTS),
    STREAMS(VOMenuType.STREAMS),
    GAMES(VOMenuType.GAMES),
}

internal sealed interface Page : Place {
    /** With the picked section over it. */
    data object Menu : Page
    data object MyMatch : Page

    /** Whom to pick against the enemies of a match. */
    data object Draft : Page
    data class Hero(val name: String, val isGuideFirst: Boolean = false) : Page
    data class Item(val key: String) : Page
    data class Article(val id: String) : Page

    /** @param target the hero or the item it opens at */
    data class Patch(val version: String, val target: PatchTarget? = null) : Page
    data class Match(val url: String) : Page
    data class Stream(val login: String) : Page

    /** @param number makes the same game that is played again a new page */
    data class Game(val id: String, val mode: GameMode, val isDaily: Boolean, val number: Int) : Page
}

/** Where the player is: the picked section and what is opened over it. */
internal class Route(start: Section, private val onSection: (Section) -> Unit) {

    var section by mutableStateOf(start)
        private set

    private val mutablePages = mutableStateListOf<Page>(Page.Menu)
    val pages: List<Page> = mutablePages

    private var games = 0

    fun pick(section: Section) {
        mutablePages.removeRange(1, mutablePages.size)
        if (section == this.section) return
        this.section = section
        onSection(section)
    }

    fun open(page: Page) {
        val opened = mutablePages.indexOf(page)
        if (opened < 0) mutablePages.add(page) else mutablePages.removeRange(opened + 1, mutablePages.size)
    }

    fun openGame(id: String, mode: GameMode, isDaily: Boolean = false) = open(Page.Game(id, mode, isDaily, ++games))

    fun back() {
        if (mutablePages.size > 1) mutablePages.removeAt(mutablePages.lastIndex)
    }
}
