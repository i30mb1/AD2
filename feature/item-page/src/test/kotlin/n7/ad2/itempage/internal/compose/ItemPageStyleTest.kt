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
import androidx.compose.ui.test.performScrollToNode
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.feature.item.page.R
import n7.ad2.itempage.internal.ItemInfoViewModel
import n7.ad2.itempage.internal.domain.vo.VOAbility
import n7.ad2.itempage.internal.domain.vo.VOFact
import n7.ad2.itempage.internal.domain.vo.VOItemPage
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
        abilities = listOf(VOAbility("Active", "Avatar", "avatar.mp3", "95", "50", emptyList(), emptyList(), emptyList(), emptyList(), emptyList())),
        properties = listOf(VOFact("Disassemble", "No")),
        recommendations = emptyList(),
        sections = emptyList(),
    )

    private fun show(playingUrl: String?) = compose.setContent {
        AppTheme(isDarkTheme = true) { ItemPageScreen(ItemInfoViewModel.State.Content(page), playingUrl, {}, {}, {}, {}, {}) }
    }

    @Test
    fun `the title of a part of the page is a heading`() {
        show(playingUrl = null)
        val title = compose.activity.getString(R.string.properties)

        compose.onNode(hasScrollAction()).performScrollToNode(hasText(title, ignoreCase = true))
        compose.onNodeWithText(title, ignoreCase = true).assert(isHeading())
    }

    @Test
    fun `the sound that is playing is the selected one`() {
        show(playingUrl = "avatar.mp3")

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.desc_play_sound)).assertIsSelected()
    }

    @Test
    fun `a sound that is not playing is not selected`() {
        show(playingUrl = null)

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.desc_play_sound)).assertIsNotSelected()
    }
}
