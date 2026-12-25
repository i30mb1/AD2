package n7.ad2.tournaments.internal

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import kotlin.time.Instant
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.tournaments.api.MatchesPage
import n7.ad2.tournaments.domain.model.MatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The text is often made larger in the settings of an iPad. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w810dp-h1080dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class LargeTextTest {

    init {
        // before the rule makes the activity
        RuntimeEnvironment.setFontScale(1.3f)
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the time of a match is whole`() {
        val live = match(1, MatchStatus.LIVE).copy(time = "Игра 1/3 · +19:40")
        val next = match(2).copy(startSeconds = 1_798_210_800)
        val viewModel = TournamentsViewModel({ Instant.fromEpochSeconds(1_798_210_800) }) { listOf(live, next) }
        compose.setContent { AppTheme(isDarkTheme = true) { MatchesPage(viewModel, onMatch = {}, openPart = { 1f }) } }
        compose.waitForIdle()

        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().map { node ->
            mutableListOf<TextLayoutResult>().also { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.single()
        }
        val times = texts.filter { Regex("\\d\\d:\\d\\d").matches(it.layoutInput.text.text) }
        assertTrue("there is a time among ${texts.map { it.layoutInput.text.text }}", times.isNotEmpty())
        val liveTime = texts.filter { it.layoutInput.text.text.contains("+19:40") }
        assertEquals(1, liveTime.size)
        assertEquals(emptyList<String>(), (times + liveTime).filter { it.multiParagraph.didExceedMaxLines }.map { it.layoutInput.text.text })
    }
}
