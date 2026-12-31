package n7.ad2.news.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.news.api.NewsList
import n7.ad2.news.api.latestPatchViewModel
import n7.ad2.news.api.newsFeedViewModel
import n7.ad2.news.internal.patch
import n7.ad2.news.internal.post
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
internal class NewsScreenTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private var isOnline = true

    private var patches: Flow<Patch> = emptyFlow()
    private val latestPatch = latestPatchViewModel(object : GetLatestPatchUseCase { override fun invoke() = patches })

    private fun show() {
        val viewModel = newsFeedViewModel { page ->
            when {
                !isOnline -> throw IOException("no internet")
                page == 1 -> listOf(post(1), post(2, isOfficial = true), post(3))
                else -> emptyList()
            }
        }
        compose.setContent { AppTheme(isDarkTheme = true) { NewsList(viewModel, onPost = { opened += it }, latestPatch, onPatch = { opened += it }) } }
    }

    private fun tap(id: StringResource) = compose.onNodeWithText(runBlocking { getString(id) }).performClick()

    @Test
    fun `a post is opened by its address`() {
        show()
        compose.onNodeWithText("Post 1").performClick()
        compose.onNodeWithText("Post 3").performClick()
        assertEquals(listOf("https://steam/1", "https://steam/3"), opened)
    }

    @Test
    fun `the newest patch is over the posts and opens its page`() {
        patches = flowOf(patch)
        show()
        compose.onNodeWithText("Patch\u00a07.42a").assertIsDisplayed()
        compose.onNodeWithText("2\u00a0heroes, 2\u00a0items", substring = true).performClick()
        assertEquals(listOf("7.42a"), opened)
    }

    /** The posts tell about the internet themselves. */
    @Test
    fun `without a patch there is no card`() {
        show()
        compose.onNodeWithText("Post 1").assertIsDisplayed()
        compose.onAllNodesWithText("Patch", substring = true).assertCountEquals(0)
    }

    /** The patches are kept on the phone, the posts of the iPhone are not. */
    @Test
    @Config(qualifiers = "w750dp-h360dp-land-xhdpi")
    fun `the kept patch is opened without the internet and does not lie under the error`() {
        patches = flowOf(patch)
        isOnline = false
        show()
        compose.onNodeWithText("Patch\u00a07.42a").assertIsDisplayed().performClick()
        assertEquals(listOf("7.42a"), opened)
        val card = compose.onNodeWithText("Patch\u00a07.42a").getUnclippedBoundsInRoot()
        assertTrue("$card", compose.onNodeWithText("no internet").getUnclippedBoundsInRoot().top >= card.bottom)

        isOnline = true
        compose.onNodeWithText("Retry").performScrollTo().performClick()
        compose.onNodeWithText("Post 1").assertExists()
    }

    @Test
    fun `a filter leaves its posts`() {
        show()
        tap(Res.string.news_filter_official)
        compose.onAllNodesWithText("Post", substring = true).assertCountEquals(1)
        tap(Res.string.news_filter_press)
        compose.onAllNodesWithText("Post", substring = true).assertCountEquals(2)
        tap(Res.string.news_filter_all)
        compose.onAllNodesWithText("Post", substring = true).assertCountEquals(3)
    }

    @Test
    fun `without the internet the list tells about it and can be asked for again`() {
        isOnline = false
        show()
        compose.onNodeWithText("no internet").assertIsDisplayed()

        isOnline = true
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("no internet").assertDoesNotExist()
        compose.onNodeWithText("Post 1").assertIsDisplayed()
    }
}
