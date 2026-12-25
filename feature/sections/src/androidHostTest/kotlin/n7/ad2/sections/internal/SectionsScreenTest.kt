package n7.ad2.sections.internal

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.material.Text
import androidx.compose.runtime.snapshots.Snapshot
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
import androidx.compose.ui.test.performTextInput
import java.io.IOException
import n7.ad2.sections.api.SectionsApp
import n7.ad2.tournaments.domain.TournamentsData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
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
    private val app by lazy { SectionsApp(phone) }

    private fun answer(url: String): String = when {
        "helix/streams" in url -> """{"data":[{"id":"1","user_login":"topson","user_name":"Topson","title":"mid only","viewer_count":321}]}"""
        "dota2.ru/esport/matches" in url -> MATCHES
        else -> throw IOException("no internet")
    }

    private fun open() = compose.setContent { SectionsScreen(app) { Text("the match is here") } }

    private fun tab(name: String) = compose.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    private fun wait(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun type(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.waitForIdle()
    }

    @Test
    fun `the search of a section waits while the player looks at the others`() {
        open()
        tab("Heroes").assertIsSelected()
        type("axe")
        tab("My match").performClick()
        compose.onNodeWithText("the match is here").assertIsDisplayed()
        tab("Heroes").performClick()
        compose.onNodeWithText("axe").assertIsDisplayed()
        assertEquals("HEROES", phone.section)
    }

    @Test
    fun `a hero is opened over the list without the bar and back leads to the list`() {
        open()
        type("axe")
        compose.onNode(hasText("Axe") or hasContentDescription("Axe")).performClick()
        wait("Berserker's Call")
        compose.onAllNodesWithText("My match").assertCountEquals(0)
        compose.runOnUiThread { app.route.back() }
        compose.waitForIdle()
        tab("Heroes").assertIsSelected()
        compose.onNodeWithText("axe").assertIsDisplayed()
    }

    @Test
    fun `the page goes after the finger and stays when it changes its mind`() {
        open()
        compose.runOnUiThread { app.route.open(Page.Hero("Axe")) }
        wait("Berserker's Call")
        compose.onAllNodesWithText("My match").assertCountEquals(0)
        val back = compose.activity.onBackPressedDispatcher
        fun event(progress: Float) = BackEventCompat(progress * 400f, 300f, progress, BackEventCompat.EDGE_LEFT)

        compose.runOnUiThread { back.dispatchOnBackStarted(event(0f)) }
        compose.waitForIdle()
        compose.runOnUiThread { back.dispatchOnBackProgressed(event(0.4f)) }
        compose.waitForIdle()
        compose.onAllNodesWithText("My match").assertCountEquals(1)
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        compose.waitForIdle()
        compose.onAllNodesWithText("My match").assertCountEquals(0)

        compose.runOnUiThread {
            back.dispatchOnBackStarted(event(0f))
            back.dispatchOnBackProgressed(event(0.4f))
            back.onBackPressed()
        }
        compose.waitForIdle()
        tab("Heroes").assertIsSelected()
        assertEquals(listOf<Page>(Page.Root(Section.HEROES)), app.route.pages(Section.HEROES).toList())
    }

    @Test
    fun `two quick touches of the bar do not leave the screen in the middle`() {
        open()
        compose.runOnUiThread { app.route.open(Page.Hero("Axe")) }
        compose.waitForIdle()
        compose.runOnUiThread {
            app.route.pick(Section.HEROES)
            app.route.pick(Section.ITEMS)
        }
        compose.waitForIdle()
        tab("Items").assertIsSelected()
    }

    @Test
    fun `an item leads to its page`() {
        open()
        tab("Items").performClick()
        type("blink dagger")
        compose.onAllNodes(hasText("Blink Dagger") or hasContentDescription("Blink Dagger")).onFirst().performClick()
        wait("2,250")
    }

    @Test
    fun `without the internet the news tell about it`() {
        open()
        tab("News").performClick()
        wait("no internet")
    }

    @Test
    fun `the matches and the streams are beside the news and stay picked`() {
        open()
        tab("News").performClick()
        tab("Tournaments").performClick()
        wait("Team Spirit")
        assertEquals(TournamentsData.USER_AGENT, phone.loaded.last().second)
        tab("Streams").performClick()
        wait("Topson")
        tab("Heroes").performClick()
        tab("News").performClick()
        wait("Topson")
    }

    @Test
    fun `a match that does not come has a way back`() {
        phone.section = "news"
        open()
        compose.runOnUiThread { app.open("match/https://dota2.ru/esport/dota2/match/1/") }
        wait("no internet")
        assertEquals("https://dota2.ru/esport/dota2/match/1/", phone.loaded.last().first)
        compose.onNode(hasContentDescription("Back")).performClick()
        wait("My match")
    }

    @Test
    fun `a stream is opened over the list and its player is let go with the page`() {
        open()
        tab("News").performClick()
        tab("Streams").performClick()
        wait("Topson")
        compose.onNodeWithText("Topson", substring = true).performClick()
        wait("the video")
        compose.onAllNodesWithText("My match").assertCountEquals(0)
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
        val games = app.stores.of(Page.Root(Section.GAMES))
        compose.runOnUiThread { app.route.pick(Section.HEROES) }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)
        val heroes = app.stores.of(Page.Root(Section.HEROES))
        assertNotSame(games, app.stores.of(Page.Root(Section.GAMES)))

        compose.runOnUiThread { app.route.pick(Section.GAMES) }
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)
        assertSame(heroes, app.stores.of(Page.Root(Section.HEROES)))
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
        compose.onAllNodesWithText("My match").assertCountEquals(0)
    }
}

private const val MATCHES = """
<div class="list-match-item">
<a class="cybersport-matches__matches-match-wrap" href="/esport/matches/1/">
<div class="cybersport-matches__matches-block-left"><span class="cybersport-matches__matches-name">Team Spirit</span></div>
<div class="cybersport-matches__matches-time"><div class="live"><span>1</span></div></div>
<div class="cybersport-matches__matches-block-right"><span class="cybersport-matches__matches-name">Tundra</span></div>
</a></div>"""
