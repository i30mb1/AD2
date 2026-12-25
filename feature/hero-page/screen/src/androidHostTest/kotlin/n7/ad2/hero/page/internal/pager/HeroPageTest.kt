package n7.ad2.hero.page.internal.pager

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Text
import androidx.compose.ui.Modifier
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
import n7.ad2.hero.page.api.HeroPageTab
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

/** The iPhone has no replies yet: the page is whole without their tab. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h891dp")
class HeroPageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(responses: HeroPageTab?) {
        val viewModel = HeroPageViewModel(
            heroName = "Axe",
            getDescription = object : GetHeroDescriptionUseCase { override fun invoke(name: String) = flowOf(HeroDescription(name = "Axe")) },
            getGuide = object : GetGuideForHeroUseCase { override fun invoke(name: String) = flowOf(emptyList<Guide>()) },
            getMatchups = object : GetMatchupsUseCase { override suspend fun invoke(heroName: String): Matchups? = null },
            io = Dispatchers.Unconfined,
        )
        compose.setContent { AppTheme(isDarkTheme = true) { HeroPage("Axe", viewModel, onBack = {}, responses = responses) } }
    }

    @Test
    fun `without the replies the guide is the second tab`() {
        show(responses = null)
        compose.onAllNodes(isSelectable() and hasText("Replies")).assertCountEquals(0)

        compose.onNode(isSelectable() and hasText("Guides")).performClick()

        compose.onNodeWithText("The guide is not loaded yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the replies stand between the description and the guide`() {
        show(HeroPageTab("Replies", trailing = { Text("EN") }) { Text("Axe is ready", Modifier.fillMaxWidth()) })
        compose.onAllNodes(hasText("EN")).assertCountEquals(0)

        compose.onNode(isSelectable() and hasText("Replies")).performClick()

        compose.onNodeWithText("Axe is ready").assertIsDisplayed()
        compose.onNodeWithText("EN").assertIsDisplayed()

        compose.onNode(isSelectable() and hasText("Guides")).performClick()

        compose.onNodeWithText("The guide is not loaded yet", substring = true).assertIsDisplayed()
        compose.onAllNodes(hasText("EN")).assertCountEquals(0)
    }
}
