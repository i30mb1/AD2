package n7.ad2.tournaments.internal.match

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.tournaments.api.MatchPage
import n7.ad2.tournaments.api.matchViewModel
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.internal.details
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
internal class MatchPageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var reads = 0
    private var answer: () -> MatchDetails = { details(scoreLeft = reads) }
    private val asked = mutableListOf<String>()
    private var isBrowserGone = false

    private fun show(onChannel: ((String) -> Unit)? = null) {
        val viewModel = matchViewModel {
            reads++
            answer()
        }
        val browser = object : UriHandler {
            override fun openUri(uri: String) {
                asked += uri
                if (isBrowserGone) throw IllegalArgumentException("Can't open $uri")
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides browser) {
                AppTheme(isDarkTheme = true) { MatchPage(viewModel, onBack = { asked += "back" }, onChannel) }
            }
        }
        compose.waitForIdle()
    }

    private fun wait(seconds: Int) {
        compose.mainClock.advanceTimeBy(seconds * 1000L)
        compose.waitForIdle()
    }

    @Test
    fun `a match that is on changes in place every half a minute`() {
        show()
        compose.onNodeWithText("1:0").assertIsDisplayed()
        wait(31)
        compose.onNodeWithText("2:0").assertIsDisplayed()
        wait(31)
        compose.onNodeWithText("3:0").assertIsDisplayed()
    }

    @Test
    fun `nothing is read while the page is not on the screen`() {
        show()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        wait(300)
        assertEquals(1, reads)

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        wait(31)
        assertEquals(2, reads)
    }

    @Test
    fun `a failed read keeps what is shown and is tried again`() {
        show()
        answer = { throw IOException("no internet") }
        wait(31)
        compose.onNodeWithText("1:0").assertIsDisplayed()
        answer = { details(status = MatchStatus.FINISHED, scoreLeft = 2) }
        wait(31)
        compose.onNodeWithText("2:0").assertIsDisplayed()
        wait(300)
        assertEquals(3, reads)
    }

    @Test
    fun `a page that did not come can be asked for again`() {
        answer = { throw IOException("no internet") }
        show()
        answer = { details(scoreLeft = 1) }
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("1:0").assertIsDisplayed()
    }

    @Test
    fun `there is a way back while the page loads and when it does not come`() {
        val slow = CompletableDeferred<MatchDetails>()
        val viewModel = matchViewModel { slow.await() }
        // the loading is never still
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { MatchPage(viewModel, onBack = { asked += "back" }) } }
        compose.onNodeWithContentDescription("Back").performClick()

        slow.completeExceptionally(IOException("no internet"))
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("no internet").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("back", "back"), asked)
    }

    @Test
    fun `a match that was not played shows what the site calls it`() {
        answer = { details(status = MatchStatus.FINISHED, technicalScore = "П:ТЛ") }
        show()
        compose.onNodeWithText("П:ТЛ").assertIsDisplayed()
        compose.onNodeWithText("0:0").assertDoesNotExist()
    }

    @Test
    fun `a channel of Twitch is opened by the app when it can`() {
        answer = { details(twitchChannel = "dota2ti", streamUrl = "https://player.twitch.tv/?channel=dota2ti") }
        show(onChannel = { asked += "channel $it" })
        compose.onNodeWithText("Watch stream").performClick()
        assertEquals(listOf("channel dota2ti"), asked)
    }

    @Test
    fun `a channel of Twitch is a page of the internet when the app has no player`() {
        answer = { details(twitchChannel = "dota2ti", streamUrl = "https://player.twitch.tv/?channel=dota2ti") }
        show()
        compose.onNodeWithText("Watch stream").performClick()
        assertEquals(listOf("https://www.twitch.tv/dota2ti"), asked)
    }

    @Test
    fun `an address nobody opens does not close the app`() {
        answer = { details(streamUrl = "https://kick.com/a b") }
        isBrowserGone = true
        show()
        compose.onNodeWithText("Watch stream").performClick()
        assertEquals(listOf("https://kick.com/a b"), asked)
    }

    @Test
    fun `another broadcast is always a page of the internet`() {
        answer = { details(streamUrl = "https://kick.com/a") }
        show(onChannel = { asked += "channel $it" })
        compose.onNodeWithText("Watch stream").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("https://kick.com/a", "back"), asked)
    }
}
