package n7.ad2.news.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.IOException
import kotlinx.coroutines.runBlocking
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.news.api.NewsList
import n7.ad2.news.api.newsFeedViewModel
import n7.ad2.news.internal.post
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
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

    private fun show() {
        val viewModel = newsFeedViewModel { page ->
            when {
                !isOnline -> throw IOException("no internet")
                page == 1 -> listOf(post(1), post(2, isOfficial = true), post(3))
                else -> emptyList()
            }
        }
        compose.setContent { AppTheme(isDarkTheme = true) { NewsList(viewModel, onPost = { opened += it }) } }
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
