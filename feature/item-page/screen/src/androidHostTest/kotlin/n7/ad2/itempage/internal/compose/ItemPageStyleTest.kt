package n7.ad2.itempage.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import kotlinx.coroutines.runBlocking
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.itempage.internal.ItemInfoViewModel
import n7.ad2.itempage.internal.domain.vo.VOAbility
import n7.ad2.itempage.internal.domain.vo.VOFact
import n7.ad2.itempage.internal.domain.vo.VOItemPage
import n7.ad2.itempage.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the item page says with size and color alone has to be there for a screen reader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class ItemPageStyleTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val page = VOItemPage(
        title = "Black King Bar",
        imageUrl = "",
        cost = 4050,
        boughtFrom = null,
        description = null,
        bonuses = emptyList(),
        recipe = null,
        upgrades = emptyList(),
        abilities = listOf(VOAbility("Active", "Avatar", "avatar.mp3", "95", "50", emptyList(), emptyList(), emptyList(), emptyList(), listOf("First note", "Second note"))),
        properties = listOf(VOFact("Disassemble", "No")),
        recommendations = emptyList(),
        sections = emptyList(),
    )

    private fun text(resource: StringResource) = runBlocking { getString(resource) }

    private fun show(playingUrl: String?) = compose.setContent {
        AppTheme(isDarkTheme = true) { ItemPageScreen(ItemInfoViewModel.State.Content(page), playingUrl, {}, {}, {}, {}, {}) }
    }

    @Test
    fun `the title of a part of the page is a heading`() {
        show(playingUrl = null)
        val title = text(Res.string.properties)

        compose.onNode(hasScrollAction()).performScrollToNode(hasText(title, ignoreCase = true))
        compose.onNodeWithText(title, ignoreCase = true).assert(isHeading())
    }

    @Test
    fun `the sound that is playing is the selected one`() {
        show(playingUrl = "avatar.mp3")

        compose.onNodeWithContentDescription(text(Res.string.desc_play_sound)).assertIsSelected()
    }

    @Test
    fun `a sound that is not playing is not selected`() {
        show(playingUrl = null)

        compose.onNodeWithContentDescription(text(Res.string.desc_play_sound)).assertIsNotSelected()
    }

    @Test
    fun `the numbers stand inside of their texts`() {
        show(playingUrl = null)

        compose.onNodeWithText("4,050").assertExists()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("95 s"))
        compose.onNodeWithText("95 s").assertExists()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Notes (2)"))
        compose.onNodeWithText("Notes (2)").performClick()
        compose.onNodeWithText("Second note").assertExists()
    }
}
