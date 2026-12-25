package n7.ad2.hero.page.internal.pager

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.heroes.domain.model.HeroAttributes
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.HeroRole
import n7.ad2.heroes.domain.model.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An iPad has place for all the facts of a hero, with the text made larger in its settings too. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w810dp-h1080dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BannerWordsTest {

    init {
        // before the rule makes the activity
        RuntimeEnvironment.setFontScale(1.3f)
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the facts and the attributes are not cut`() {
        val mars = HeroDescription(
            name = "Mars",
            roles = listOf(HeroRole(Role.DURABLE, 3), HeroRole(Role.DISABLER, 2)),
            attributes = HeroAttributes(strength = 23.0, strengthGain = 3.7, agility = 18.0, agilityGain = 1.7, intelligence = 21.0, intelligenceGain = 2.1),
        )
        compose.setContent { AppTheme(isDarkTheme = true) { HeroBanner("Mars", artUrl = "", description = mars, collapse = { 0f }, onBack = {}) } }

        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().map { node ->
            mutableListOf<TextLayoutResult>().also { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.single()
        }
        assertTrue("the gain of the intelligence is there", texts.any { it.layoutInput.text.text == "+2.1" })
        val cut = texts.filter { it.multiParagraph.didExceedMaxLines || (0 until it.lineCount).any(it::isLineEllipsized) || it.multiParagraph.maxIntrinsicWidth > it.size.width + 1 }
        assertEquals(emptyList<String>(), cut.map { it.layoutInput.text.text })
    }
}
