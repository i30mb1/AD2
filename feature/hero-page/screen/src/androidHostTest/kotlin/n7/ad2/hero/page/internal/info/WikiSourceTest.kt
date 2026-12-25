package n7.ad2.hero.page.internal.info

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.internal.info.components.StrategySection
import n7.ad2.heroes.domain.model.HeroWiki
import n7.ad2.heroes.domain.model.Playstyle
import n7.ad2.heroes.domain.model.WikiBlock
import n7.ad2.heroes.domain.model.WikiEntry
import n7.ad2.heroes.domain.model.WikiSection
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A reader sees which guides a person checked and which came from the wiki as they are. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class WikiSourceTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val wiki = HeroWiki(
        playstyle = Playstyle("How to play", listOf("<b>Strong</b> disable"), listOf("Slow")),
        tips = listOf(WikiSection("General", 3, listOf(WikiEntry(null, null, listOf("Stay behind"))))),
    )

    private fun show(verified: Set<WikiBlock>) =
        compose.setContent { AppTheme(isDarkTheme = true) { StrategySection(wiki.copy(verified = verified)) } }

    private fun assertLabels(wiki: Int, person: Int) {
        compose.onAllNodesWithText("DOTA 2 WIKI").assertCountEquals(wiki)
        compose.onAllNodesWithText("CHECKED BY A PERSON").assertCountEquals(person)
    }

    @Test
    fun `a guide from the wiki names the wiki once`() {
        show(emptySet())
        assertLabels(wiki = 1, person = 0)
    }

    @Test
    fun `a checked guide says so once`() {
        show(setOf(WikiBlock.PLAYSTYLE, WikiBlock.TIPS))
        assertLabels(wiki = 0, person = 1)
    }

    @Test
    fun `tips from the wiki under a checked playstyle keep their own label`() {
        show(setOf(WikiBlock.PLAYSTYLE))
        assertLabels(wiki = 1, person = 1)
    }

    @Test
    fun `bold words of pros are shown without tags`() {
        show(emptySet())
        compose.onNodeWithText("Strong disable").assertExists()
    }
}
