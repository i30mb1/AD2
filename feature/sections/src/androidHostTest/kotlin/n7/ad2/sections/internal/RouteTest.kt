package n7.ad2.sections.internal

import n7.ad2.games.room.GameMode
import org.junit.Assert.assertEquals
import org.junit.Test

internal class RouteTest {

    private val saved = mutableListOf<Section>()
    private val route = Route(Section.HEROES, onSection = { saved += it })

    @Test
    fun `a page is opened over the menu and the section under it stays`() {
        route.pick(Section.STREAMS)
        route.open(Page.MyMatch)
        assertEquals(listOf(Page.Menu, Page.MyMatch), route.pages.toList())
        route.back()
        assertEquals(listOf<Page>(Page.Menu), route.pages.toList())
        assertEquals(Section.STREAMS, route.section)
        assertEquals(listOf(Section.STREAMS), saved)
    }

    @Test
    fun `the open section picked once more is not opened anew`() {
        route.pick(Section.HEROES)
        assertEquals(emptyList<Section>(), saved)
    }

    /** Two fingers: one opens a hero, the other touches the menu that is leaving. */
    @Test
    fun `a section picked under a page closes the page`() {
        route.open(Page.Hero("Axe"))
        route.pick(Section.ITEMS)
        assertEquals(listOf<Page>(Page.Menu), route.pages.toList())
    }

    @Test
    fun `back never leaves the app without the menu`() {
        route.open(Page.Hero("Axe"))
        route.back()
        route.back()
        assertEquals(listOf<Page>(Page.Menu), route.pages.toList())
    }

    @Test
    fun `a page that is already under this one is returned to`() {
        // an item leads to the parts of its recipe and they lead back to it
        route.open(Page.Item("bfury"))
        route.open(Page.Item("quelling_blade"))
        route.open(Page.Item("bfury"))
        assertEquals(listOf(Page.Menu, Page.Item("bfury")), route.pages.toList())
    }

    @Test
    fun `the same game played again is a new page`() {
        route.openGame("mid", GameMode.SOLO)
        route.back()
        route.openGame("mid", GameMode.SOLO)
        assertEquals(listOf(Page.Menu, Page.Game("mid", GameMode.SOLO, isDaily = false, number = 2)), route.pages.toList())
    }
}
