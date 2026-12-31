package n7.ad2.itempage.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.itempage.api.ItemPage
import n7.ad2.itempage.api.itemInfoViewModel
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domain.usecase.GetItemsUseCase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The player belongs to the system, the page only tells it what to play and when to be silent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class ItemSoundTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val player = mutableListOf<String>()
    private val sound get() = compose.onNodeWithContentDescription("Play the sound")

    @Test
    fun `a tap plays the sound and the next one stops it`() {
        val viewModel = itemInfoViewModel(
            itemName = "black_king_bar",
            getItems = object : GetItemsUseCase {
                override fun invoke(): Flow<List<Item>> = flowOf(emptyList())
            },
            readAsset = { """{"name":"Black King Bar","abilities":[{"abilityName":"Active: Avatar","audioUrl":"avatar.mp3"}]}""" },
            hasAsset = { false },
            language = { "en" },
            changedIn = emptyFlow(),
            io = Dispatchers.Unconfined,
        )
        compose.setContent {
            AppTheme(isDarkTheme = true) { ItemPage(viewModel, onBack = {}, onItem = {}, onHero = {}, onPatch = {}, onPlay = { player += "play $it" }, onStop = { player += "stop" }) }
        }
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Play the sound"))

        sound.performClick()
        sound.assertIsSelected()
        sound.performClick()
        sound.assertIsNotSelected()
        assertEquals(listOf("play avatar.mp3", "stop"), player)

        sound.performClick()
        compose.runOnUiThread { viewModel.onEndPlaying() }
        sound.assertIsNotSelected()
    }
}
