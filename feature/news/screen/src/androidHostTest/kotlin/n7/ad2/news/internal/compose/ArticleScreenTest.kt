package n7.ad2.news.internal.compose

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.runBlocking
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.items.domain.model.ArticleBlock
import n7.ad2.items.domain.model.ArticleText
import n7.ad2.news.internal.ArticleViewModel
import n7.ad2.news.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
internal class ArticleScreenTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val taps = mutableListOf<String>()
    private val header = ArticleViewModel.Header("Patch 7.42", imageUrl = "", source = "Valve", date = "7 October 2025", author = "flynnch", isOfficial = true, url = "https://steam/1")

    private fun show(blocks: List<ArticleBlock> = emptyList(), isError: Boolean = false) = compose.setContent {
        AppTheme(isDarkTheme = true) {
            ArticleScreen(ArticleViewModel.State(header, blocks, isLoading = false, isError = isError), onBack = { taps += "back" }, onRetry = { taps += "retry" })
        }
    }

    private fun text(id: StringResource) = runBlocking { getString(id) }

    @Test
    fun `the page has who wrote it and all the blocks`() {
        show(listOf(ArticleBlock.Heading(listOf(ArticleText("Heroes", isBold = true))), ArticleBlock.ListItem(listOf(ArticleText("Fixed "), ArticleText("Bane", link = "https://dota2.com")))))
        listOf("VALVE", "7 October 2025 · flynnch", "Patch 7.42", "Heroes", "Fixed Bane").forEach { compose.onNodeWithText(it).assertIsDisplayed() }

        compose.onNodeWithContentDescription(text(Res.string.news_back)).performClick()
        assertEquals(listOf("back"), taps)
    }

    @Test
    fun `a page that did not come can be asked for again`() {
        show(isError = true)
        compose.onNodeWithText(text(Res.string.news_article_error)).assertIsDisplayed()
        compose.onNodeWithText(text(Res.string.news_retry).uppercase()).performClick()
        assertEquals(listOf("retry"), taps)
    }

    @Test
    fun `another app gets the title and the address of the post`() {
        show()
        compose.onNodeWithContentDescription(text(Res.string.news_share)).performClick()

        val chooser = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertEquals(text(Res.string.news_share), chooser.getStringExtra(Intent.EXTRA_TITLE))
        val send = checkNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals("Patch 7.42", send.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals("Patch 7.42\nhttps://steam/1", send.getStringExtra(Intent.EXTRA_TEXT))
    }
}
