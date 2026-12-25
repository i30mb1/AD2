package n7.ad2.hero.page.internal.pager

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.Dispatchers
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

    private fun show() {
        val viewModel = HeroPageViewModel(
            heroName = "Axe",
            getDescription = object : GetHeroDescriptionUseCase { override fun invoke(name: String) = flowOf(HeroDescription(name = "Axe")) },
            getGuide = object : GetGuideForHeroUseCase { override fun invoke(name: String) = flowOf(emptyList<Guide>()) },
            getMatchups = object : GetMatchupsUseCase { override suspend fun invoke(heroName: String): Matchups? = null },
            io = Dispatchers.Unconfined,
        )
        compose.setContent { AppTheme(isDarkTheme = true) { HeroPage("Axe", viewModel, onBack = {}) } }
    }

    @Test
    fun `without the replies the guide is the second tab`() {
        show()
        compose.onAllNodes(isSelectable() and hasText("Sounds")).assertCountEquals(0)

        compose.onNode(isSelectable() and hasText("Guides")).performClick()

        compose.onNodeWithText("The guide is not loaded yet", substring = true).assertIsDisplayed()
    }
}
