package n7.ad2.sections.internal

import n7.ad2.games.room.GameMode
import org.junit.Assert.assertEquals
import org.junit.Test

internal class RouteTest {

    private val saved = mutableListOf<Section>()
    private val route = Route(Section.HEROES, onSection = { saved += it })

    @Test
    fun `every section keeps what was opened in it`() {
        route.open(Page.Hero("Axe"))
        route.pick(Section.ITEMS)
        assertEquals(listOf<Page>(Page.Root(Section.ITEMS)), route.pages(route.section).toList())
        route.pick(Section.HEROES)
        assertEquals(listOf(Page.Root(Section.HEROES), Page.Hero("Axe")), route.pages(route.section).toList())
        assertEquals(listOf(Section.ITEMS, Section.HEROES), saved)
    }

    @Test
    fun `the section that is open leads to its beginning`() {
        route.open(Page.Hero("Axe"))
        route.open(Page.Item("blink"))
        route.pick(Section.HEROES)
        assertEquals(listOf<Page>(Page.Root(Section.HEROES)), route.pages(Section.HEROES).toList())
    }

    /** The others in the room would wait for a player who looks at something else. */
    @Test
    fun `a game with the others ends with its section and a game alone waits`() {
        route.pick(Section.GAMES)
        route.openGame("mid", GameMode.SOLO)
        route.openGame("xo", GameMode.VERSUS)
        route.pick(Section.NEWS)
        assertEquals(listOf(Page.Root(Section.GAMES), Page.Game("mid", GameMode.SOLO, isDaily = false, number = 1)), route.pages(Section.GAMES).toList())
    }

    @Test
    fun `back never leaves a section empty`() {
        route.open(Page.Hero("Axe"))
        route.back()
        route.back()
        assertEquals(listOf<Page>(Page.Root(Section.HEROES)), route.pages(Section.HEROES).toList())
    }

    @Test
    fun `a page that is already under this one is returned to`() {
        // an item leads to the parts of its recipe and they lead back to it
        route.open(Page.Item("bfury"))
        route.open(Page.Item("quelling_blade"))
        route.open(Page.Item("bfury"))
        assertEquals(listOf(Page.Root(Section.HEROES), Page.Item("bfury")), route.pages(Section.HEROES).toList())
    }
}
