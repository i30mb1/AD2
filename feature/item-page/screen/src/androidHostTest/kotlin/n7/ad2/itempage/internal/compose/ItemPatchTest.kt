package n7.ad2.itempage.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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

/** The item page has no history of its own: the newest patch that touched the item is one tap away. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h763dp-mdpi")
internal class ItemPatchTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()

    private fun show(changedIn: Flow<String>) {
        val viewModel = itemInfoViewModel(
            itemName = "eye_of_skadi",
            getItems = object : GetItemsUseCase {
                override fun invoke(): Flow<List<Item>> = flowOf(emptyList())
            },
            readAsset = { """{"name":"Eye of Skadi"}""" },
            hasAsset = { false },
            language = { "en" },
            changedIn = changedIn,
            io = Dispatchers.Unconfined,
        )
        compose.setContent { AppTheme(isDarkTheme = true) { ItemPage(viewModel, onBack = {}, onItem = {}, onHero = {}, onPatch = { opened += it }, onPlay = {}, onStop = {}) } }
    }

    @Test
    fun `the page does not wait for the patch and leads to it when it comes`() {
        val internet = CompletableDeferred<String>()
        show(flow { emit(internet.await()) })
        compose.onNodeWithText("Eye of Skadi").assertIsDisplayed()
        compose.onAllNodesWithText("Changed in", substring = true).assertCountEquals(0)

        internet.complete("7.42a")

        compose.onNodeWithText("Changed in\u00a07.42a").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("7.42a"), opened)
    }

    @Test
    fun `without the internet the page is whole and says nothing`() {
        show(flow { throw IOException("no internet") })
        compose.onNodeWithText("Eye of Skadi").assertIsDisplayed()
        compose.onAllNodesWithText("Changed in", substring = true).assertCountEquals(0)
    }
}
