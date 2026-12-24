package n7.ad2.hero.page.internal.info

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.internal.info.domain.vo.VOHeroInfo
import n7.ad2.hero.page.internal.matchups.VOMatchups
import n7.ad2.hero.page.internal.matchups.toVOMatchups
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.Matchup
import n7.ad2.heroes.domain.model.Matchups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The matchups come from the app itself: they are on the page without the internet and without a guide. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class InfoMatchupsTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val matchups: VOMatchups = Matchups(
        day = LocalDate.of(2026, 12, 24),
        winrate = 47.6,
        strong = listOf(Matchup("Medusa", "", advantage = 8.0, winrate = 57.3)),
        weak = listOf(Matchup("Axe", "", advantage = -4.8, winrate = 43.4)),
    ).toVOMatchups()

    private val info = VOHeroInfo("", HeroDescription(name = "Anti-Mage", bio = "Bio", trivia = emptyList(), changes = emptyList()), emptyList())

    private fun open(matchups: VOMatchups?) = compose.setContent { AppTheme(isDarkTheme = true) { HeroInfoContent(info, guide = null, matchups = matchups) } }

    @Test
    fun `numbers are whole percents with a sign`() {
        assertEquals("+8%", matchups.strong.single().advantage)
        assertEquals("−5%", matchups.weak.single().advantage)
        assertEquals("57%", matchups.strong.single().winrate)
        assertEquals("48%", matchups.winrate)
    }

    @Test
    fun `the page shows the advantage, what it means and how old it is`() {
        open(matchups)

        compose.onNodeWithText("+8%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("−5%").assertIsDisplayed()
        compose.onNodeWithText("Public matches · Dec 24").assertIsDisplayed()
        compose.onNodeWithText("How much more or less often the hero wins than the strength of both heroes suggests").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a tap opens the winrate against every enemy and the usual one`() {
        open(matchups)

        compose.onNodeWithText("+8%").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("usually wins 48%").assertIsDisplayed()
        compose.onNodeWithText("wins 57%").assertIsDisplayed()
        compose.onNodeWithText("wins 43%").assertIsDisplayed()
    }

    // without the real graphics every letter is one pixel wide and everything fits
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h740dp-xhdpi", fontScale = 1.3f)
    fun `with a large font on a narrow phone nothing is cut or glued together`() {
        val enemies = List(8) { Matchup("Outworld Destroyer", "", advantage = 4.0, winrate = 55.0) }
        open(Matchups(LocalDate.of(2026, 12, 24), 50.0, enemies, enemies.mapIndexed { i, it -> it.copy(advantage = if (i == 0) -12.0 else -4.0) }).toVOMatchups())

        val strong = nodes("+4%")
        val weak = nodes("−12%") + nodes("−4%")
        listOf(strong, weak).forEach { side ->
            assertTrue("${side.size} are shown", side.size in 3..5)
            assertTrue("a number is cut", side.none { it.isCut() })
            assertTrue("numbers are glued", side.zipWithNext().all { (one, next) -> one.boundsInRoot.right < next.boundsInRoot.left })
        }

        compose.onAllNodesWithText("+4%", useUnmergedTree = true).onFirst().performScrollTo().performClick()
        compose.waitForIdle()
        listOf("Outworld Destroyer", "wins 55%").forEach { text ->
            assertEquals(16, nodes(text).size)
            assertTrue("$text is cut", nodes(text).none { it.isCut() })
        }
    }

    private fun nodes(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes()

    private fun SemanticsNode.isCut(): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        return layouts.single().run { multiParagraph.maxIntrinsicWidth > layoutInput.constraints.maxWidth }
    }

    @Test
    fun `a hero without numbers has no section`() {
        open(null)

        compose.onNodeWithText("MATCHUPS").assertDoesNotExist()
    }
}
