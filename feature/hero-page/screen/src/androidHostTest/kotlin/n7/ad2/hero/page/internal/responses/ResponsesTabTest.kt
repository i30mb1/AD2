package n7.ad2.hero.page.internal.responses

import androidx.activity.ComponentActivity
import androidx.compose.material.Text
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.api.HeroPage
import n7.ad2.hero.page.api.HeroPageViewModel
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.api.HeroResponses
import n7.ad2.hero.page.api.ResponseFiles
import n7.ad2.hero.page.api.ResponsesPhone
import n7.ad2.hero.page.api.ResponsesViewModel
import n7.ad2.heroes.domain.model.Guide
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.Matchups
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The voice of a hero as a tab of the page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h891dp")
class ResponsesTabTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private open class PhoneFake : ResponsesPhone {
        val log = mutableListOf<String>()
        var onEnd: (Throwable?) -> Unit = {}
        override fun play(address: String, onEnd: (error: Throwable?) -> Unit) {
            log += "play $address"
            this.onEnd = onEnd
        }

        override fun stop() {
            log += "stop"
        }

        override fun progress() = 0.5f
        override fun showError(error: Throwable) {
            log += "error ${error.message}"
        }
    }

    /** The iPhone. */
    private class SharingPhone : PhoneFake() {
        override val share = { path: String -> log += "share $path" }
    }

    private object Files : ResponseFiles {
        override fun saved(heroName: String): List<String> = emptyList()
        override suspend fun save(response: HeroResponse): String = "/saved/${response.fileName}"
    }

    private fun show(phone: ResponsesPhone, categories: Int = 1) {
        val lines = (1..categories).joinToString(prefix = "[", postfix = "]") { """{"category": "Category $it", "responses": [{"audio_url": "https://wiki/axe_$it.mp3", "title": "Axe is ready $it"}]}""" }
        val page = HeroPageViewModel(
            heroName = "Axe",
            getDescription = object : GetHeroDescriptionUseCase { override fun invoke(name: String) = flowOf(HeroDescription(name = "Axe")) },
            getGuide = object : GetGuideForHeroUseCase { override fun invoke(name: String) = flowOf(emptyList<Guide>()) },
            getMatchups = object : GetMatchupsUseCase { override suspend fun invoke(heroName: String): Matchups? = null },
            changedIn = emptyFlow(),
            io = Dispatchers.Unconfined,
        )
        val responses = HeroResponses(ResponsesViewModel("Axe", "en", { lines }, { true }, Files, Dispatchers.Unconfined), phone) { Text("Set ${it.title}") }
        compose.setContent { AppTheme(isDarkTheme = true) { HeroPage("Axe", page, onBack = {}, onPatch = {}, responses = responses) } }
        tab("Sounds").performClick()
    }

    private fun tab(title: String): SemanticsNodeInteraction = compose.onNode(isSelectable() and hasText(title))

    @Test
    fun `the replies stand between the description and the guide, their language is switched only over them`() {
        show(PhoneFake())
        compose.onNodeWithText("Axe is ready 1").assertIsDisplayed()
        tab("EN").assertIsSelected()

        tab("Guides").performClick()

        compose.onNodeWithText("The guide is not loaded yet", substring = true).assertIsDisplayed()
        compose.onAllNodesWithText("EN").assertCountEquals(0)

        tab("Info").performClick()

        compose.onAllNodesWithText("EN").assertCountEquals(0)
    }

    @Test
    fun `a line is played until it is over`() {
        val phone = PhoneFake()
        show(phone)

        compose.onNodeWithContentDescription("Play").performClick()
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
        compose.runOnIdle { phone.onEnd(null) }

        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
        assertEquals(listOf("play https://wiki/axe_1.mp3"), phone.log)
    }

    @Test
    fun `the second tap stops the line, a broken one is told about`() {
        val phone = PhoneFake()
        show(phone)
        compose.onNodeWithText("Axe is ready 1").performClick()
        compose.onNodeWithText("Axe is ready 1").performClick()
        compose.onNodeWithText("Axe is ready 1").performClick()

        compose.runOnIdle { phone.onEnd(IOException("no internet")) }

        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
        assertEquals(listOf("play https://wiki/axe_1.mp3", "stop", "play https://wiki/axe_1.mp3", "error no internet"), phone.log)
    }

    @Test
    fun `another tab is silent`() {
        val phone = PhoneFake()
        show(phone)
        compose.onNodeWithContentDescription("Play").performClick()

        tab("Guides").performClick()
        compose.waitForIdle()

        assertEquals("stop", phone.log.last())
    }

    @Test
    fun `a hidden app is silent`() {
        val phone = PhoneFake()
        show(phone)
        compose.onNodeWithContentDescription("Play").performClick()

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(listOf("play https://wiki/axe_1.mp3", "stop"), phone.log)

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    @Test
    fun `the row of the categories does not turn the tab at its end`() {
        show(PhoneFake(), categories = 2)

        compose.onNode(isSelectable() and hasText("Category 1")).performTouchInput { swipeLeft(startX = right, endX = left - 300f) }
        compose.waitForIdle()

        tab("Sounds").assertIsSelected()
    }

    @Test
    fun `the phone adds its own actions, only the one that shares has them`() {
        show(PhoneFake())
        compose.onNodeWithContentDescription("Download or set as ringtone").performClick()

        compose.onNodeWithText("Set Axe is ready 1").assertIsDisplayed()
        compose.onAllNodesWithText("Share").assertCountEquals(0)
    }

    @Test
    fun `a line that is not on the phone yet is saved and shared`() {
        val phone = SharingPhone()
        show(phone)
        compose.onAllNodesWithContentDescription("Download or share").onFirst().performClick()

        compose.onNodeWithText("Share").performClick()
        compose.waitForIdle()

        assertEquals(listOf("share /saved/axe_1.mp3"), phone.log)
    }
}
