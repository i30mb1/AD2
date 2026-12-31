package n7.ad2.sections.internal

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.material.Text
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import java.io.IOException
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.sections.api.SectionsApp
import n7.ad2.tournaments.domain.TournamentsData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h850dp")
internal class SectionsScreenTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val phone = PhoneFake(answer = ::answer)
    private var hasNews = false
    private val app by lazy { SectionsApp(phone) }

    private fun answer(url: String): String = when {
        "helix/streams" in url -> """{"data":[{"id":"1","user_login":"topson","user_name":"Topson","title":"mid only","viewer_count":321}]}"""
        "dota2.ru/esport/matches" in url -> MATCHES
        "patchnoteslist" in url -> """{"patches":[{"patch_number":"7.43","patch_timestamp":1799000000}]}"""
        "patchnotes?version=7.43" in url -> PATCH
        "GetNewsForApp" in url && hasNews -> """{"appnews":{"newsitems":[{"title":"Winter is here","url":"https://steam/1","feed_type":1}]}}"""
        else -> throw IOException("no internet")
    }

    private fun open() = compose.setContent { SectionsScreen(app) { onBack -> Text("the match is here", Modifier.clickable(onClick = onBack)) } }

    private fun tab(name: String) = compose.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    private fun assertMenuGone() = compose.onAllNodesWithText("My match").assertCountEquals(0)

    private fun wait(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun type(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.waitForIdle()
    }

    @Test
    fun `the card of the section that is already shown opens it`() {
        open()
        tab("Items").performClick()
        compose.waitForIdle()
        assertEquals(0f, app.menu.openPart, 0f)
        tab("Items").performClick()
        compose.waitForIdle()
        assertEquals(1f, app.menu.openPart, 0f)
    }

    /** The tournaments and the streams were once hidden inside the news. */
    @Test
    fun `every section is in the menu as on Android`() {
        open()
        listOf("My match", "Heroes", "Items", "News", "Tournaments", "Streams", "Games").forEach { tab(it).performScrollTo().assertIsDisplayed() }
        tab("Heroes").assertIsSelected()
        wait("128 heroes")
        wait("LIVE · 1 match")
        wait("LIVE · 321 watching")
        compose.onNodeWithText("v1.0").assertIsDisplayed()
        compose.onNodeWithText("DEVICE").assertIsDisplayed()
    }

    @Test
    fun `the search of a section waits while the player looks at the others`() {
        open()
        type("axe")
        tab("Items").performClick()
        compose.onAllNodesWithText("axe").assertCountEquals(0)
        assertEquals("ITEMS", phone.section)
        tab("Heroes").performClick()
        compose.onNodeWithText("axe").assertIsDisplayed()
        assertEquals("HEROES", phone.section)
    }

    @Test
    fun `my match opens over the menu, leads back to it and is not new any more`() {
        open()
        tab("Streams").performClick()
        compose.onNodeWithText("new").assertIsDisplayed()
        tab("My match").performClick()
        compose.onNodeWithText("the match is here").assertIsDisplayed()
        assertMenuGone()
        compose.onNodeWithText("the match is here").performClick()
        tab("Streams").assertIsSelected()
        compose.onAllNodesWithText("new").assertCountEquals(0)
        assertEquals(true, phone.isMatchOpened)
        assertEquals("STREAMS", phone.section)
    }

    @Test
    fun `a hero is opened over the menu and back leads to the list as it was`() {
        open()
        compose.runOnUiThread { app.menu.openAtOnce() }
        type("axe")
        compose.onNode(hasText("Axe") or hasContentDescription("Axe")).performClick()
        wait("Berserker's Call")
        assertMenuGone()
        compose.runOnUiThread { app.route.back() }
        compose.waitForIdle()
        compose.onNodeWithText("axe").assertIsDisplayed()
        assertEquals(1f, app.menu.openPart, 0f)
    }

    @Test
    fun `the help with the pick is over the heroes and its enemies wait while a hero is looked at`() {
        open()
        compose.runOnUiThread { app.menu.openAtOnce() }
        compose.onNodeWithText("Pick a hero against the enemies").performClick()
        compose.waitForIdle()
        assertMenuGone()
        compose.onAllNodes(hasContentDescription("Add an enemy")).onFirst().performClick()
        type("antimage")
        compose.onNodeWithText("Anti-Mage").performClick()
        wait("Strong against Anti-Mage")

        compose.onAllNodesWithText("Strong against Anti-Mage", substring = true).onFirst().performClick()
        compose.waitForIdle()
        assertTrue("${app.route.pages.toList()}", app.route.pages.last() is Page.Hero)
        compose.runOnUiThread { app.route.back() }
        wait("Strong against Anti-Mage")
        compose.onNodeWithText("Clear all").performClick()
        compose.onNode(hasContentDescription("Anti-Mage")).assertDoesNotExist()
    }

    @Test
    fun `from my match the help with the pick leads back to the match`() {
        compose.setContent { SectionsScreen(app) { Text("pick", Modifier.clickable(onClick = app::openDraft)) } }
        compose.runOnUiThread { app.open("companion") }
        compose.onNodeWithText("pick").performClick()
        wait("Mark the enemies")
        assertEquals(listOf(Page.Menu, Page.MyMatch, Page.Draft), app.route.pages.toList())

        compose.onNode(hasContentDescription("Back")).performClick()
        compose.onNodeWithText("pick").assertIsDisplayed()
    }

    /** The pictures for the App Store are made without fingers. */
    @Test
    fun `a hero asked for with the guide opens on the guide`() {
        app.open("hero/Axe/guide")
        open()
        tab("Guides").assertIsSelected()
    }

    @Test
    fun `the page goes after the finger and stays when it changes its mind`() {
        open()
        compose.runOnUiThread { app.route.open(Page.Hero("Axe")) }
        wait("Berserker's Call")
        assertMenuGone()
        val back = compose.activity.onBackPressedDispatcher
        fun event(progress: Float) = BackEventCompat(progress * 400f, 300f, progress, BackEventCompat.EDGE_LEFT)

        compose.runOnUiThread { back.dispatchOnBackStarted(event(0f)) }
        compose.waitForIdle()
        compose.runOnUiThread { back.dispatchOnBackProgressed(event(0.4f)) }
        compose.waitForIdle()
        compose.onAllNodesWithText("My match").assertCountEquals(1)
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        compose.waitForIdle()
        assertMenuGone()

        compose.runOnUiThread {
            back.dispatchOnBackStarted(event(0f))
            back.dispatchOnBackProgressed(event(0.4f))
            back.onBackPressed()
        }
        compose.waitForIdle()
        tab("Heroes").assertIsSelected()
        assertEquals(listOf<Page>(Page.Menu), app.route.pages.toList())
    }

    @Test
    fun `a card touched while a page leaves the menu closes the page`() {
        open()
        compose.runOnUiThread { app.route.open(Page.Hero("Axe")) }
        compose.waitForIdle()
        compose.runOnUiThread { app.route.pick(Section.ITEMS) }
        compose.waitForIdle()
        tab("Items").assertIsSelected()
    }

    @Test
    fun `an item leads to its page`() {
        open()
        tab("Items").performClick()
        compose.runOnUiThread { app.menu.openAtOnce() }
        type("blink dagger")
        compose.onAllNodes(hasText("Blink Dagger") or hasContentDescription("Blink Dagger")).onFirst().performClick()
        wait("2,250")
        assertEquals(Page.Item("blink_dagger"), app.route.pages.last())
    }

    @Test
    fun `without the internet the news tell about it`() {
        open()
        tab("News").performClick()
        wait("no internet")
    }

    @Test
    fun `the newest patch is over the news and its heroes and items lead to their pages and back`() {
        hasNews = true
        phone.section = "news"
        open()
        compose.runOnUiThread { app.menu.openAtOnce() }
        wait("1\u00a0hero, 1\u00a0item")
        compose.onNodeWithText("Patch\u00a07.43").performClick()
        wait("The patch made it stronger")
        assertEquals(Page.Patch("7.43"), app.route.pages.last())

        compose.onNodeWithText("Axe").performClick()
        wait("Changed in\u00a07.43")
        compose.onNodeWithText("Changed in\u00a07.43").performClick()
        compose.waitForIdle()
        assertEquals(Page.Patch("7.43", PatchTarget.Hero("Axe")), app.route.pages.last())

        compose.onNodeWithText("Blink Dagger").performClick()
        wait("2,250")
        compose.onNodeWithText("Changed in\u00a07.43").performClick()
        compose.waitForIdle()
        assertEquals(Page.Patch("7.43", PatchTarget.Item("blink_dagger")), app.route.pages.last())
    }

    @Test
    fun `the matches and the streams are sections of their own`() {
        open()
        tab("Tournaments").performClick()
        wait("Team Spirit")
        assertEquals(TournamentsData.USER_AGENT, phone.loaded.last().second)
        assertEquals("TOURNAMENTS", phone.section)
        tab("Streams").performClick()
        wait("Topson")
        tab("Streams").assertIsSelected()
    }

    /** What iosApp/check.sh asks for is looked at without the menu. */
    @Test
    fun `an asked section takes the whole screen`() {
        phone.section = "tournaments"
        app.open("")
        open()
        wait("Team Spirit")
        assertEquals(1f, app.menu.openPart, 0f)
        compose.runOnUiThread { app.open("companion") }
        compose.onNodeWithText("the match is here").assertIsDisplayed()
    }

    /** The section was written down by the version where the match was one of them. */
    @Test
    fun `an unknown section leads to the heroes`() {
        phone.section = "MATCH"
        open()
        tab("Heroes").assertIsSelected()
    }

    @Test
    fun `a match that does not come has a way back`() {
        phone.section = "news"
        open()
        compose.runOnUiThread { app.open("match/https://dota2.ru/esport/dota2/match/1/") }
        wait("no internet")
        assertEquals("https://dota2.ru/esport/dota2/match/1/", phone.loaded.last().first)
        compose.onNode(hasContentDescription("Back")).performClick()
        compose.waitForIdle()
        assertEquals(listOf<Page>(Page.Menu), app.route.pages.toList())
    }

    @Test
    fun `a stream is opened over the list and its player is let go with the page`() {
        open()
        tab("Streams").performClick()
        wait("Topson")
        compose.runOnUiThread { app.menu.openAtOnce() }
        compose.onNodeWithText("Topson", substring = true).performClick()
        wait("the video")
        assertMenuGone()
        compose.runOnUiThread { app.route.back() }
        wait("Topson")
        assertEquals("release", phone.players.last())
    }

    @Test
    fun `the replies are a tab of the hero`() {
        open()
        compose.runOnUiThread { app.route.open(Page.Hero("Axe")) }
        wait("Berserker's Call")
        tab("Sounds").performClick()
        wait("Axe")
        compose.onNode(hasText("RU")).assertIsDisplayed()
    }

    /** Its view model holds the room: Android closes it with the section too. */
    @Test
    fun `the list of the games is closed with its section and the other lists are not`() {
        phone.section = "games"
        compose.mainClock.autoAdvance = false
        open()
        val games = app.stores.of(Section.GAMES)
        compose.runOnUiThread { app.route.pick(Section.HEROES) }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)
        val heroes = app.stores.of(Section.HEROES)
        assertNotSame(games, app.stores.of(Section.GAMES))

        compose.runOnUiThread { app.route.pick(Section.GAMES) }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)
        assertSame(heroes, app.stores.of(Section.HEROES))
        tab("Games").assertIsSelected()
    }

    @Test
    fun `a game is opened from its section`() {
        phone.section = "games"
        // the pictures of the games are never still
        compose.mainClock.autoAdvance = false
        open()
        tab("Games").assertIsSelected()
        compose.runOnUiThread { app.open("game/invoker") }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)
        assertMenuGone()
    }

    @Test
    fun `the hero of the day is opened and named by the heroes of the app`() {
        open()
        compose.runOnUiThread { app.open("game/guess") }
        wait("Who is this hero?")

        compose.onNode(hasSetTextAction()).performTextInput("antima")
        wait("Anti-Mage")
    }
}

private const val PATCH = """{"patch_number":"7.43","patch_timestamp":1799000000,
"heroes":[{"hero_id":2,"hero_notes":[{"indent_level":1,"note":"The patch made it stronger"}]}],
"items":[{"ability_id":1,"ability_notes":[{"indent_level":1,"note":"It is cheaper"}]}]}"""

private const val MATCHES = """
<div class="list-match-item">
<a class="cybersport-matches__matches-match-wrap" href="/esport/matches/1/">
<div class="cybersport-matches__matches-block-left"><span class="cybersport-matches__matches-name">Team Spirit</span></div>
<div class="cybersport-matches__matches-time"><div class="live"><span>1</span></div></div>
<div class="cybersport-matches__matches-block-right"><span class="cybersport-matches__matches-name">Tundra</span></div>
</a></div>"""
