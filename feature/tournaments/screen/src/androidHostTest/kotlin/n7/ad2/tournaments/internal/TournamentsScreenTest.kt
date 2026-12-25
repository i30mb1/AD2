package n7.ad2.tournaments.internal

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.tournaments.api.MatchesPage
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.TournamentMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
internal class TournamentsScreenTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private var answer: () -> List<TournamentMatch> = { listOf(match(1, MatchStatus.LIVE), match(2), match(3, MatchStatus.FINISHED)) }

    private var now = Instant.fromEpochSeconds(1_798_210_800)
    private var reads = 0

    private fun show(openPart: () -> Float = { 1f }) {
        val viewModel = TournamentsViewModel({ now }) {
            reads++
            answer()
        }
        compose.setContent { AppTheme(isDarkTheme = true) { MatchesPage(viewModel, onMatch = { opened += it }, openPart) } }
        compose.waitForIdle()
    }

    @Test
    fun `a match is opened by its address`() {
        show()
        compose.onNodeWithText("Team 1").performClick()
        compose.onNodeWithText("Team 3").performClick()
        assertEquals(listOf("https://dota2.ru/match/1", "https://dota2.ru/match/3"), opened)
    }

    @Test
    fun `a filter leaves its matches`() {
        show()
        compose.onNodeWithText("Upcoming").performClick()
        compose.onNodeWithText("Team 2").assertIsDisplayed()
        compose.onAllNodesWithText("Team", substring = true).assertCountEquals(1)
    }

    @Test
    fun `without the internet there is the reason and the list can be asked for again`() {
        val online = answer
        answer = { throw IOException("no internet") }
        show()
        compose.onNodeWithText("no internet").assertIsDisplayed()

        answer = online
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("Team 1").assertIsDisplayed()
    }

    @Test
    fun `a page without matches is told about, the site has changed`() {
        answer = { emptyList() }
        show()
        compose.onNodeWithText("no matches on https://dota2.ru/esport/matches/").assertIsDisplayed()
    }

    private fun comeBackAfter(seconds: Int) {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        now += seconds.seconds
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
    }

    @Test
    fun `an old list is read again when it is shown and stays until the new one is here`() {
        show()
        answer = { listOf(match(7, MatchStatus.LIVE)) }
        comeBackAfter(30)
        compose.onNodeWithText("Team 1").assertIsDisplayed()
        assertEquals(1, reads)

        comeBackAfter(61)
        compose.onNodeWithText("Team 7").assertIsDisplayed()
        compose.onNodeWithText("Team 1").assertDoesNotExist()

        answer = { throw IOException("no internet") }
        comeBackAfter(61)
        assertEquals(3, reads)
        compose.onNodeWithText("Team 7").assertIsDisplayed()
    }

    @Test
    fun `a list that did not come is asked for when the screen is shown later`() {
        val online = answer
        answer = { throw IOException("no internet") }
        show()
        answer = online
        comeBackAfter(61)
        compose.onNodeWithText("Team 1").assertIsDisplayed()
    }

    /** The menu slides over the list: every frame moves it under the status bar, none of them builds it anew. */
    @OptIn(InternalComposeTracingApi::class)
    @Test
    fun `a moving menu does not recompose the matches`() {
        val part = mutableFloatStateOf(0f)
        show(openPart = { part.floatValue })

        val composed = mutableListOf<String>()
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                composed += info
            }

            override fun traceEventEnd() = Unit
            override fun isTraceInProgress() = true
        })
        try {
            repeat(FRAMES) {
                compose.runOnUiThread { part.floatValue += 1f / FRAMES }
                compose.waitForIdle()
            }
        } finally {
            Composer.setTracer(null)
        }

        assertTrue("$FRAMES frames recomposed ${composed.size} parts, the first are ${composed.take(3)}", composed.size <= 2)
    }
}

private const val FRAMES = 30
