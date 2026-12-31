package n7.ad2.hero.page.internal.pager

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.api.HeroPage
import n7.ad2.hero.page.api.HeroPageViewModel
import n7.ad2.heroes.domain.model.Guide
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.Matchups
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The page is whole without the voice of the hero too. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h891dp")
class HeroPageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val patches = mutableListOf<String>()

    private fun show(changedIn: Flow<String> = emptyFlow()) {
        val viewModel = HeroPageViewModel(
            heroName = "Axe",
            getDescription = object : GetHeroDescriptionUseCase { override fun invoke(name: String) = flowOf(HeroDescription(name = "Axe")) },
            getGuide = object : GetGuideForHeroUseCase { override fun invoke(name: String) = flowOf(emptyList<Guide>()) },
            getMatchups = object : GetMatchupsUseCase { override suspend fun invoke(heroName: String): Matchups? = null },
            changedIn = changedIn,
            io = Dispatchers.Unconfined,
        )
        compose.setContent { AppTheme(isDarkTheme = true) { HeroPage("Axe", viewModel, onBack = {}, onPatch = { patches += it }) } }
    }

    @Test
    fun `without the replies the guide is the second tab`() {
        show()
        compose.onAllNodes(isSelectable() and hasText("Sounds")).assertCountEquals(0)

        compose.onNode(isSelectable() and hasText("Guides")).performClick()

        compose.onNodeWithText("The guide is not loaded yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a newer patch leads to its page`() {
        show(changedIn = flowOf("7.43"))
        compose.onNodeWithText("Changed in\u00a07.43").performClick()
        assertEquals(listOf("7.43"), patches)
    }

    @Test
    @Config(qualifiers = "en-w734dp-h372dp-land")
    fun `on a lying phone the page moves under a finger that is on its header`() {
        show()
        val tab = compose.onNode(isSelectable() and hasText("Guides"))
        val before = tab.getBoundsInRoot().top

        // the tabs are in the middle of such a screen: this is where the finger is
        tab.performTouchInput { swipeUp(startY = centerY, endY = centerY - 80.dp.toPx()) }
        val folded = tab.getBoundsInRoot().top
        assertTrue("$before -> $folded", before - folded > 50.dp)

        tab.performTouchInput { swipeDown(startY = centerY, endY = centerY + 120.dp.toPx()) }
        assertEquals(before, tab.getBoundsInRoot().top)
    }
}
